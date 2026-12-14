package pl.damreboot.ownledger.spaces.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Sign-in", description = "Accounts, sessions and single sign-on")
class AuthController {

    private final Accounts accounts;
    private final SignIn signIn;
    private final MeController me;
    private final AuthProperties properties;
    private final boolean oidcEnabled;

    AuthController(
            Accounts accounts,
            SignIn signIn,
            MeController me,
            AuthProperties properties,
            ObjectProvider<ClientRegistrationRepository> oidc) {
        this.accounts = accounts;
        this.signIn = signIn;
        this.me = me;
        this.properties = properties;
        this.oidcEnabled = oidc.getIfAvailable() != null;
    }

    /**
     * @param signup {@code FIRST_ACCOUNT} on a new instance, {@code OPEN} when anyone may sign up, {@code INVITE} when
     *     an invitation link is needed
     * @param oidc the single sign-on button, or {@code null} when it is off
     */
    record AuthOptions(
            Accounts.SignupPolicy signup, @Nullable OidcOption oidc) {}

    /** @param url where the browser goes to start single sign-on */
    record OidcOption(String label, String url) {}

    record LoginRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(max = 200) String password) {}

    record SignupRequest(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(max = 100) String displayName,
            @NotBlank @Size(min = 10, max = 200) String password,
            @Nullable String invitation) {}

    @GetMapping("/options")
    @Operation(summary = "How one can sign in and sign up here; public")
    AuthOptions options() {
        var oidc = oidcEnabled
                ? new OidcOption(properties.oidc().label(), "/oauth2/authorization/" + OidcConfiguration.REGISTRATION)
                : null;
        return new AuthOptions(accounts.signupPolicy(), oidc);
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in with an e-mail and password; starts a session (cookie)")
    MeController.Me login(
            @Valid @RequestBody LoginRequest login, HttpServletRequest request, HttpServletResponse response) {
        var account = accounts.checkPassword(login.email(), login.password())
                .orElseThrow(() -> Problems.of(
                        HttpStatus.UNAUTHORIZED, "bad-credentials", "The e-mail or the password is not right."));
        signIn.start(account.id(), request, response);
        return me.describe(account);
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an account (the first one, with an invitation, or when sign-up is open) and sign in")
    MeController.Me signup(
            @Valid @RequestBody SignupRequest signup, HttpServletRequest request, HttpServletResponse response) {
        var account = accounts.signUp(signup.email(), signup.displayName(), signup.password(), signup.invitation());
        signIn.start(account.id(), request, response);
        return me.describe(account);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "End the session")
    void logout(HttpServletRequest request, HttpServletResponse response) {
        signIn.end(request, response);
    }
}
