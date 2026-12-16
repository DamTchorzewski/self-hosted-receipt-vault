package pl.damreboot.ownledger.spaces.internal;

import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.StringUtils;

/**
 * Who may create an account and how long a sign-in lasts (docs/configuration.md, "Accounts and sign-in").
 *
 * @param signup who may sign up once the first account exists
 * @param sessionMaxAge the hard limit of a session, however active it is
 * @param oidc the optional OpenID Connect provider
 * @param attempts how many sign-ins, sign-ups and invitation answers one address may send in a row before it must wait
 *     (one more every 30 seconds)
 */
@ConfigurationProperties("ownledger.auth")
record AuthProperties(
        @DefaultValue("invite") Signup signup,
        @DefaultValue("30d") Duration sessionMaxAge,
        @DefaultValue Oidc oidc,
        @DefaultValue("10") int attempts) {

    enum Signup {
        /** Only with an invitation link (the first account is always allowed). */
        INVITE,
        /** Anyone who reaches the instance. */
        OPEN
    }

    /**
     * @param issuerUri the provider's issuer (its discovery document is read at start-up); empty = OIDC off
     * @param label the text of the sign-in button
     */
    record Oidc(
            @Nullable String issuerUri,
            @Nullable String clientId,
            @Nullable String clientSecret,
            @DefaultValue("Single sign-on") String label) {

        boolean enabled() {
            return StringUtils.hasText(issuerUri) && StringUtils.hasText(clientId);
        }
    }
}
