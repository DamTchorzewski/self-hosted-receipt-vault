package pl.damreboot.ownledger.spaces.internal;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;
import pl.damreboot.ownledger.spaces.api.Role;

/** Creating accounts and checking passwords. */
@Service
class Accounts {

    /** A real hash of nothing, checked when the e-mail is unknown, so both answers take the same time. */
    private final String unknownUserHash;

    private final UserAccounts users;
    private final OidcIdentities identities;
    private final Spaces spaces;
    private final Memberships memberships;
    private final Invitations invitations;
    private final PasswordEncoder passwords;
    private final AuthProperties properties;
    private final SpaceDefaults defaults;
    private final Clock clock;

    Accounts(
            UserAccounts users,
            OidcIdentities identities,
            Spaces spaces,
            Memberships memberships,
            Invitations invitations,
            PasswordEncoder passwords,
            AuthProperties properties,
            SpaceDefaults defaults,
            Clock clock) {
        this.users = users;
        this.identities = identities;
        this.spaces = spaces;
        this.memberships = memberships;
        this.invitations = invitations;
        this.passwords = passwords;
        this.properties = properties;
        this.defaults = defaults;
        this.clock = clock;
        this.unknownUserHash = passwords.encode("not a password of anyone");
    }

    /** What the sign-in page offers before anyone signs in. */
    @Transactional(readOnly = true)
    SignupPolicy signupPolicy() {
        if (users.count() == 0) {
            return SignupPolicy.FIRST_ACCOUNT;
        }
        return properties.signup() == AuthProperties.Signup.OPEN ? SignupPolicy.OPEN : SignupPolicy.INVITE;
    }

    enum SignupPolicy {
        FIRST_ACCOUNT,
        OPEN,
        INVITE
    }

    /** The account whose password this is, or empty. Takes the same time whether the e-mail is known or not. */
    @Transactional(readOnly = true)
    Optional<UserAccount> checkPassword(String email, String password) {
        var account = users.findByEmail(UserAccount.normaliseEmail(email));
        var hash = account.map(UserAccount::passwordHash).orElse(null);
        var matches = passwords.matches(password, hash != null ? hash : unknownUserHash);
        return matches && hash != null ? account : Optional.empty();
    }

    /**
     * Creates an account. The first account of the instance is its administrator and gets a space; later ones need an
     * invitation unless sign-up is open, and join the invitation's space (or get their own).
     */
    @Transactional
    UserAccount signUp(String email, String displayName, String password, @Nullable String invitationToken) {
        var policy = signupPolicy();
        var invitation = invitationToken != null ? usableInvitation(invitationToken) : null;
        if (policy == SignupPolicy.INVITE && invitation == null) {
            throw Problems.of(
                    HttpStatus.FORBIDDEN,
                    "signup-closed",
                    "New accounts need an invitation link from a member of this instance.");
        }
        var normalised = UserAccount.normaliseEmail(email);
        if (users.findByEmail(normalised).isPresent()) {
            throw emailTaken();
        }
        var now = clock.instant();
        var account = users.save(new UserAccount(
                normalised, displayName, passwords.encode(password), policy == SignupPolicy.FIRST_ACCOUNT, now));
        if (invitation != null) {
            join(invitation, account.id());
        } else {
            createFirstSpace(account.id());
        }
        return account;
    }

    /** The account of an OIDC sign-in: by the provider's subject, then by a verified e-mail, else a new one. */
    @Transactional
    UserAccount signInWithOidc(
            String issuer, String subject, @Nullable String email, boolean emailVerified, String name) {
        var key = new OidcIdentity.Key(issuer, subject);
        var known = identities.findById(key).flatMap(identity -> users.findById(identity.userId()));
        if (known.isPresent()) {
            return known.get();
        }
        if (email == null || email.isBlank()) {
            throw Problems.of(HttpStatus.FORBIDDEN, "oidc-no-email", "The provider did not share an e-mail address.");
        }
        var now = clock.instant();
        var byEmail = users.findByEmail(UserAccount.normaliseEmail(email));
        UserAccount account;
        if (byEmail.isPresent()) {
            if (!emailVerified) {
                throw Problems.of(
                        HttpStatus.FORBIDDEN,
                        "oidc-email-unverified",
                        "An account with this e-mail exists; the provider must confirm the address to link it.");
            }
            account = byEmail.get();
        } else {
            // The provider decides who may sign in, so its users get an account without an invitation.
            var first = users.count() == 0;
            account = users.save(new UserAccount(email, name.isBlank() ? email : name, null, first, now));
            createFirstSpace(account.id());
        }
        identities.save(new OidcIdentity(issuer, subject, account.id(), now));
        return account;
    }

    @Transactional(readOnly = true)
    Optional<UserAccount> find(UUID userId) {
        return users.findById(userId);
    }

    @Transactional
    UserAccount rename(UUID userId, String displayName) {
        var account = users.findById(userId).orElseThrow(() -> Problems.notFound("account"));
        account.rename(displayName);
        return account;
    }

    @Transactional
    void changePassword(UUID userId, @Nullable String current, String replacement) {
        var account = users.findById(userId).orElseThrow(() -> Problems.notFound("account"));
        var hash = account.passwordHash();
        // An OIDC-only account sets its first password without a current one.
        if (hash != null && (current == null || !passwords.matches(current, hash))) {
            throw Problems.of(HttpStatus.BAD_REQUEST, "wrong-password", "The current password is not right.");
        }
        account.changePasswordHash(passwords.encode(replacement));
    }

    Invitation usableInvitation(String token) {
        return invitations
                .findByTokenHash(Tokens.hash(token))
                .filter(invitation -> invitation.usableAt(clock.instant()))
                .orElseThrow(() -> Problems.of(
                        HttpStatus.NOT_FOUND,
                        "invitation-invalid",
                        "This invitation link was used already, has expired or was withdrawn."));
    }

    /** Joins the invitation's space; an existing member keeps the higher of the two roles. */
    void join(Invitation invitation, UUID userId) {
        var now = clock.instant();
        var key = new Membership.Key(invitation.spaceId(), userId);
        var existing = memberships.findById(key);
        if (existing.isPresent()) {
            if (!existing.get().role().includes(invitation.role())) {
                existing.get().changeRole(invitation.role());
            }
        } else {
            memberships.save(new Membership(invitation.spaceId(), userId, invitation.role(), now));
        }
        invitation.accept(userId, now);
    }

    private void createFirstSpace(UUID userId) {
        var space = spaces.save(new Space(defaults.name(), defaults.currency(), clock.instant()));
        memberships.save(new Membership(space.id(), userId, Role.OWNER, clock.instant()));
    }

    private static ErrorResponseException emailTaken() {
        return Problems.of(HttpStatus.CONFLICT, "email-taken", "An account with this e-mail address exists already.");
    }
}
