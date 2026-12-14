package pl.damreboot.ownledger.spaces.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Personal API tokens: created, listed, revoked, and checked on every request that carries one. */
@Service
class ApiTokenService {

    static final String PREFIX = "olt_";

    /** {@code last_used_at} is written at most this often, so a busy script does not write on every call. */
    private static final Duration USE_RESOLUTION = Duration.ofMinutes(1);

    private final ApiTokens tokens;
    private final Clock clock;

    ApiTokenService(ApiTokens tokens, Clock clock) {
        this.tokens = tokens;
        this.clock = clock;
    }

    record NewToken(ApiToken token, String secret) {}

    @Transactional
    NewToken create(UUID userId, String name, @Nullable Duration lifetime) {
        var now = clock.instant();
        var secret = Tokens.generate(PREFIX);
        var token = tokens.save(new ApiToken(
                userId,
                name,
                Tokens.hash(secret),
                secret.substring(0, PREFIX.length() + 6),
                now,
                lifetime != null ? now.plus(lifetime) : null));
        return new NewToken(token, secret);
    }

    @Transactional(readOnly = true)
    List<ApiToken> list(UUID userId) {
        return tokens.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    void revoke(UUID userId, UUID tokenId) {
        tokens.delete(tokens.findByIdAndUserId(tokenId, userId).orElseThrow(() -> Problems.notFound("token")));
    }

    /** The valid token with this secret, marked as used. */
    @Transactional
    Optional<ApiToken> authenticate(String secret) {
        if (!secret.startsWith(PREFIX)) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        var token = tokens.findByTokenHash(Tokens.hash(secret)).filter(t -> t.validAt(now));
        token.ifPresent(t -> {
            var last = t.lastUsedAt();
            if (last == null || last.plus(USE_RESOLUTION).isBefore(now)) {
                t.markUsed(now);
            }
        });
        return token;
    }
}
