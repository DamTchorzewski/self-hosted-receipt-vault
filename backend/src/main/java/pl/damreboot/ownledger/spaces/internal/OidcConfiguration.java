package pl.damreboot.ownledger.spaces.internal;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.ClientRegistrations;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.util.StringUtils;

/**
 * Sign-in through an OpenID Connect provider (Authentik, Keycloak, Pocket ID, …), on when {@code OIDC_ISSUER_URI} and
 * {@code OIDC_CLIENT_ID} are set. The provider's discovery document is read at start-up. Authorization code with PKCE;
 * the redirect URI to register at the provider is {@code <public URL>/login/oauth2/code/oidc}.
 */
@Configuration(proxyBeanMethods = false)
@Conditional(OidcConfiguration.Enabled.class)
class OidcConfiguration {

    static final String REGISTRATION = "oidc";

    @Bean
    ClientRegistrationRepository clientRegistrationRepository(AuthProperties properties) {
        var oidc = properties.oidc();
        var issuer = java.util.Objects.requireNonNull(oidc.issuerUri());
        var clientId = java.util.Objects.requireNonNull(oidc.clientId());
        ClientRegistration.Builder builder = ClientRegistrations.fromIssuerLocation(issuer)
                .registrationId(REGISTRATION)
                .clientName(oidc.label())
                .clientId(clientId)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .scope("openid", "profile", "email");
        var secret = oidc.clientSecret();
        if (StringUtils.hasText(secret)) {
            builder.clientSecret(secret);
        } else {
            // A public client (no secret) relies on PKCE alone.
            builder.clientAuthenticationMethod(
                    org.springframework.security.oauth2.core.ClientAuthenticationMethod.NONE);
        }
        return new InMemoryClientRegistrationRepository(builder.build());
    }

    static final class Enabled implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            var environment = context.getEnvironment();
            return StringUtils.hasText(environment.getProperty("ownledger.auth.oidc.issuer-uri"))
                    && StringUtils.hasText(environment.getProperty("ownledger.auth.oidc.client-id"));
        }
    }
}
