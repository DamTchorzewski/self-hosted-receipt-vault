package pl.damreboot.ownledger.spaces.internal;

import java.time.Clock;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.spaces.api.Role;
import pl.damreboot.ownledger.spaces.api.SpaceDeleted;
import pl.damreboot.ownledger.spaces.api.SpaceDirectory;

/** Spaces, their members and invitations. The callers have checked the role already (SpaceAccessInterceptor). */
@Service
class SpaceService implements SpaceDirectory {

    static final Duration DEFAULT_INVITATION_LIFETIME = Duration.ofDays(7);

    private final Spaces spaces;
    private final Memberships memberships;
    private final Invitations invitations;
    private final UserAccounts users;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    SpaceService(
            Spaces spaces,
            Memberships memberships,
            Invitations invitations,
            UserAccounts users,
            Clock clock,
            ApplicationEventPublisher events) {
        this.spaces = spaces;
        this.memberships = memberships;
        this.invitations = invitations;
        this.users = users;
        this.clock = clock;
        this.events = events;
    }

    record SpaceView(UUID id, String name, String currency, Role role) {}

    record MemberView(UUID userId, String email, String displayName, Role role, java.time.Instant joinedAt) {}

    record NewInvitation(Invitation invitation, String token) {}

    /** The spaces a user belongs to, by name. */
    @Transactional(readOnly = true)
    List<SpaceView> spacesOf(UUID userId) {
        var roles = memberships.findByUser(userId).stream()
                .collect(Collectors.toMap(Membership::spaceId, Membership::role));
        return spaces.findByIdIn(List.copyOf(roles.keySet())).stream()
                .map(space -> new SpaceView(
                        space.id(), space.name(), space.currency(), roles.getOrDefault(space.id(), Role.VIEWER)))
                .sorted(Comparator.comparing(SpaceView::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional
    SpaceView create(UUID userId, String name, String currency) {
        var now = clock.instant();
        var space = spaces.save(new Space(name, currency, now));
        memberships.save(new Membership(space.id(), userId, Role.OWNER, now));
        return new SpaceView(space.id(), space.name(), space.currency(), Role.OWNER);
    }

    @Transactional(readOnly = true)
    SpaceView view(SpaceId spaceId, Role role) {
        var space = load(spaceId);
        return new SpaceView(space.id(), space.name(), space.currency(), role);
    }

    @Transactional
    SpaceView update(
            SpaceId spaceId,
            Role role,
            @org.jspecify.annotations.Nullable String name,
            @org.jspecify.annotations.Nullable String currency) {
        var space = load(spaceId);
        if (name != null) {
            space.rename(name);
        }
        if (currency != null) {
            space.changeCurrency(currency);
        }
        return new SpaceView(space.id(), space.name(), space.currency(), role);
    }

    /**
     * Deletes the space; the database removes its memberships, invitations and documents (ON DELETE CASCADE), and
     * {@link SpaceDeleted} lets the documents module remove the files.
     */
    @Transactional
    void delete(SpaceId spaceId) {
        spaces.delete(load(spaceId));
        events.publishEvent(new SpaceDeleted(spaceId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Member> members(SpaceId spaceId) {
        return memberViews(spaceId).stream()
                .map(m -> new Member(m.userId(), m.email(), m.displayName(), m.role()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<String> currency(SpaceId spaceId) {
        return spaces.findById(spaceId.value()).map(Space::currency);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean instanceAdmin(UUID userId) {
        return users.findById(userId).map(UserAccount::instanceAdmin).orElse(false);
    }

    @Transactional(readOnly = true)
    List<MemberView> memberViews(SpaceId spaceId) {
        var all = memberships.findBySpace(spaceId.value());
        var accounts = users.findByIdIn(all.stream().map(Membership::userId).toList()).stream()
                .collect(Collectors.toMap(UserAccount::id, Function.identity()));
        var views = new java.util.ArrayList<MemberView>();
        for (var m : all) {
            var account = accounts.get(m.userId());
            if (account != null) {
                views.add(new MemberView(m.userId(), account.email(), account.displayName(), m.role(), m.joinedAt()));
            }
        }
        return List.copyOf(views);
    }

    /** Changes a member's role; the space always keeps at least one owner. */
    @Transactional
    MemberView changeRole(SpaceId spaceId, UUID userId, Role role) {
        var membership = membership(spaceId, userId);
        if (membership.role() == Role.OWNER && role != Role.OWNER) {
            requireAnotherOwner(spaceId);
        }
        membership.changeRole(role);
        var account = users.findById(userId).orElseThrow(() -> Problems.notFound("member"));
        return new MemberView(userId, account.email(), account.displayName(), role, membership.joinedAt());
    }

    /** Removes a member (or the caller leaves); the last owner cannot go, the space is deleted instead. */
    @Transactional
    void remove(SpaceId spaceId, UUID userId) {
        var membership = membership(spaceId, userId);
        if (membership.role() == Role.OWNER) {
            requireAnotherOwner(spaceId);
        }
        memberships.delete(membership);
    }

    @Transactional
    NewInvitation invite(SpaceId spaceId, UUID createdBy, Role role, Duration lifetime) {
        var now = clock.instant();
        var token = Tokens.generate("oli_");
        var invitation = invitations.save(
                new Invitation(spaceId.value(), role, Tokens.hash(token), createdBy, now, now.plus(lifetime)));
        return new NewInvitation(invitation, token);
    }

    @Transactional(readOnly = true)
    List<Invitation> openInvitations(SpaceId spaceId) {
        return invitations.findOpen(spaceId.value(), clock.instant());
    }

    @Transactional
    void withdraw(SpaceId spaceId, UUID invitationId) {
        invitations.delete(invitations
                .findByIdAndSpaceId(invitationId, spaceId.value())
                .orElseThrow(() -> Problems.notFound("invitation")));
    }

    private Space load(SpaceId spaceId) {
        return spaces.findById(spaceId.value()).orElseThrow(Problems::spaceNotFound);
    }

    private Membership membership(SpaceId spaceId, UUID userId) {
        return memberships
                .findById(new Membership.Key(spaceId.value(), userId))
                .orElseThrow(() -> Problems.notFound("member"));
    }

    private void requireAnotherOwner(SpaceId spaceId) {
        if (memberships.countOwners(spaceId.value()) < 2) {
            throw Problems.of(
                    HttpStatus.CONFLICT,
                    "last-owner",
                    "A space needs an owner: make another member an owner first, or delete the space.");
        }
    }
}
