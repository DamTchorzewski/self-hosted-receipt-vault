package pl.damreboot.ownledger.spaces.internal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Slows down password guessing and account spam: each client address may try signing in, signing up and accepting
 * invitations a few times in a row ({@code OWNLEDGER_SIGNIN_ATTEMPTS}, 10), then once every {@link #REFILL} (a token
 * bucket kept in memory). Past that the answer is 429 with {@code Retry-After}. Behind a reverse proxy the address
 * comes from {@code X-Forwarded-For} ({@code server.forward-headers-strategy}), so the proxy must set it.
 */
final class SignInLimiter extends OncePerRequestFilter {

    static final Duration REFILL = Duration.ofSeconds(30);

    /** Buckets kept at most; past this, full ones are dropped first. Enough for a homelab, bounded for a flood. */
    private static final int MAX_CLIENTS = 10_000;

    private static final Set<String> LIMITED = Set.of("/api/auth/login", "/api/auth/signup");

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final int burst;
    private final Clock clock;
    private final ObjectMapper json;

    SignInLimiter(int burst, Clock clock, ObjectMapper json) {
        this.burst = burst;
        this.clock = clock;
        this.json = json;
    }

    /** What a client has left, in milliseconds of waiting: one attempt costs {@link #REFILL}. */
    private record Bucket(long credit, Instant at) {}

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equals(request.getMethod())) {
            return true;
        }
        var path = request.getRequestURI().substring(request.getContextPath().length());
        return !(LIMITED.contains(path) || (path.startsWith("/api/invitations/") && path.endsWith("/accept")));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var wait = take(request.getRemoteAddr());
        if (wait.isZero()) {
            chain.doFilter(request, response);
            return;
        }
        response.setHeader("Retry-After", Long.toString(Math.max(1, wait.toSeconds())));
        Problems.write(
                response,
                json,
                HttpStatus.TOO_MANY_REQUESTS,
                "too-many-attempts",
                "Too many attempts from this address. Wait a moment and try again.");
    }

    /** Takes a token for the client; zero when there was one, otherwise how long until there is. */
    Duration take(String client) {
        var now = clock.instant();
        var cost = REFILL.toMillis();
        if (buckets.size() >= MAX_CLIENTS) {
            buckets.values().removeIf(bucket -> refilled(bucket, now) >= burst * cost);
        }
        var before = new long[1];
        buckets.compute(client, (key, old) -> {
            var credit = old == null ? burst * cost : refilled(old, now);
            before[0] = credit;
            return new Bucket(credit >= cost ? credit - cost : credit, now);
        });
        return before[0] >= cost ? Duration.ZERO : Duration.ofMillis(cost - before[0]);
    }

    private long refilled(Bucket bucket, Instant now) {
        var elapsed = Math.max(0, Duration.between(bucket.at(), now).toMillis());
        return Math.min(burst * REFILL.toMillis(), bucket.credit() + elapsed);
    }
}
