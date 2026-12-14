package pl.damreboot.ownledger.spaces.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponseException;

/**
 * After the provider sends the user back: finds or creates the OwnLedger account and replaces the provider's
 * authentication with the same {@link SignedInUser} session a password sign-in gets, so the rest of the app sees one
 * kind of user. Failures go back to the sign-in page with a reason it can show.
 */
@Component
class OidcSignInHandler implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

    private final Accounts accounts;
    private final SignIn signIn;

    OidcSignInHandler(Accounts accounts, SignIn signIn) {
        this.accounts = accounts;
        this.signIn = signIn;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        if (!(authentication.getPrincipal() instanceof OidcUser user)) {
            response.sendRedirect("/sign-in?error=oidc");
            return;
        }
        var issuer = user.getIssuer();
        var subject = user.getSubject();
        if (issuer == null || subject == null) {
            response.sendRedirect("/sign-in?error=oidc");
            return;
        }
        try {
            var name = user.getFullName() != null ? user.getFullName() : user.getPreferredUsername();
            var account = accounts.signInWithOidc(
                    issuer.toString(),
                    subject,
                    user.getEmail(),
                    Boolean.TRUE.equals(user.getEmailVerified()),
                    name != null ? name : "");
            signIn.start(account.id(), request, response);
            response.sendRedirect("/");
        } catch (ErrorResponseException e) {
            var code = e.getBody().getProperties() != null
                    ? e.getBody().getProperties().get("code")
                    : null;
            response.sendRedirect("/sign-in?error="
                    + URLEncoder.encode(String.valueOf(code != null ? code : "oidc"), StandardCharsets.UTF_8));
        }
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        response.sendRedirect("/sign-in?error=oidc");
    }
}
