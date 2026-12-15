package pl.damreboot.ownledger.spaces.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.header.HeaderWriterFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;
import tools.jackson.databind.ObjectMapper;

/**
 * Who may call what (ADR 0006). The browser signs in with a password or OIDC and holds an {@code HttpOnly} session
 * cookie (Spring Session JDBC); scripts send {@code Authorization: Bearer olt_…}. Space roles are checked per request
 * by {@link SpaceAccessInterceptor}, not here.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    /** Public endpoints: what the sign-in page needs, the instance info, health and the contract. */
    private static final String[] PUBLIC = {
        "/api/auth/options", "/api/auth/login", "/api/auth/signup", "/api/auth/logout", "/api/system/**"
    };

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            ApiTokenService tokens,
            AuthProperties properties,
            ObjectMapper json,
            Clock clock,
            ObjectProvider<ClientRegistrationRepository> oidcClients,
            OidcSignInHandler oidcSignIn)
            throws Exception {
        RequestMatcher bearer = (HttpServletRequest request) -> {
            var header = request.getHeader("Authorization");
            return header != null && header.regionMatches(true, 0, "Bearer ", 0, 7);
        };
        http.authorizeHttpRequests(requests -> requests.requestMatchers(PUBLIC)
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/invitations/*")
                        .permitAll()
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .permitAll())
                // Double-submit cookie (XSRF-TOKEN read by the web app); a bearer token is not sent by a browser on
                // its own, so those requests need none.
                .csrf(csrf -> csrf.spa().ignoringRequestMatchers(bearer))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .securityContext(context -> context.securityContextRepository(securityContextRepository()))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .anonymous(anonymous -> {})
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, e) -> Problems.write(
                                response, json, HttpStatus.UNAUTHORIZED, "unauthenticated", "Sign in first."))
                        .accessDeniedHandler((request, response, e) -> Problems.write(
                                response,
                                json,
                                HttpStatus.FORBIDDEN,
                                "forbidden",
                                "The request was refused (a missing or stale XSRF-TOKEN, or no permission).")))
                .addFilterBefore(
                        new SessionExpiryFilter(properties.sessionMaxAge(), clock), SecurityContextHolderFilter.class)
                .addFilterBefore(new ApiTokenFilter(tokens, json), AnonymousAuthenticationFilter.class)
                .addFilterBefore(
                        new SignInLimiter(properties.attempts(), clock, json), SecurityContextHolderFilter.class)
                .headers(SecurityHeaders.all())
                .addFilterBefore(new SwaggerUiPolicy(), HeaderWriterFilter.class);

        if (oidcClients.getIfAvailable() != null) {
            http.oauth2Login(oidc -> oidc.successHandler(oidcSignIn).failureHandler(oidcSignIn));
        }
        return http.build();
    }

    /** The session keeps browser sign-ins only: a request signed with an API token never creates a session. */
    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository() {
            @Override
            public void saveContext(SecurityContext context, HttpServletRequest request, HttpServletResponse response) {
                var authentication = context.getAuthentication();
                if (authentication != null
                        && authentication.getPrincipal() instanceof SignedInUser user
                        && user.tokenId() != null) {
                    return;
                }
                super.saveContext(context, request, response);
            }
        };
    }

    /** Argon2id with Spring Security's recommended parameters; the {@code {argon2}} prefix leaves room to migrate. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new DelegatingPasswordEncoder(
                "argon2", Map.of("argon2", Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()));
    }
}
