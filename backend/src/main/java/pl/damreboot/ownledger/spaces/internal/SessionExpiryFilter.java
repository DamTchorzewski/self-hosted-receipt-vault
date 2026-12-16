package pl.damreboot.ownledger.spaces.internal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * The hard expiry of a session: however active, a session older than {@code OWNLEDGER_SESSION_MAX_AGE} is dropped and
 * the user signs in again. The idle timeout is Spring Session's own ({@code OWNLEDGER_SESSION_IDLE_TIMEOUT}).
 */
class SessionExpiryFilter extends OncePerRequestFilter {

    private final Duration maxAge;
    private final Clock clock;

    SessionExpiryFilter(Duration maxAge, Clock clock) {
        this.maxAge = maxAge;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var session = request.getSession(false);
        if (session != null) {
            var created = Instant.ofEpochMilli(session.getCreationTime());
            if (created.plus(maxAge).isBefore(clock.instant())) {
                session.invalidate();
            }
        }
        chain.doFilter(request, response);
    }
}
