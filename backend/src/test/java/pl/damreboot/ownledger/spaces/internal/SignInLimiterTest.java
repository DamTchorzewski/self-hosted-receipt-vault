package pl.damreboot.ownledger.spaces.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class SignInLimiterTest {

    private Instant now = Instant.parse("2026-12-16T10:00:00Z");

    private final Clock clock = new Clock() {
        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    private final SignInLimiter limiter =
            new SignInLimiter(3, clock, JsonMapper.builder().build());

    @Test
    void letsABurstThroughThenOneEveryThirtySeconds() {
        assertThat(limiter.take("10.0.0.1")).isZero();
        assertThat(limiter.take("10.0.0.1")).isZero();
        assertThat(limiter.take("10.0.0.1")).isZero();
        assertThat(limiter.take("10.0.0.1")).isEqualTo(Duration.ofSeconds(30));

        now = now.plusSeconds(20);
        assertThat(limiter.take("10.0.0.1")).isEqualTo(Duration.ofSeconds(10));
        now = now.plusSeconds(10);
        assertThat(limiter.take("10.0.0.1")).isZero();
        assertThat(limiter.take("10.0.0.1")).isEqualTo(Duration.ofSeconds(30));
    }

    @Test
    void countsEachAddressApart() {
        for (var i = 0; i < 3; i++) {
            limiter.take("10.0.0.1");
        }
        assertThat(limiter.take("10.0.0.1")).isPositive();
        assertThat(limiter.take("10.0.0.2")).isZero();
    }

    @Test
    void aFullBucketNeverGrowsPastTheBurst() {
        limiter.take("10.0.0.1");
        now = now.plus(Duration.ofHours(5));
        for (var i = 0; i < 3; i++) {
            assertThat(limiter.take("10.0.0.1")).isZero();
        }
        assertThat(limiter.take("10.0.0.1")).isPositive();
    }
}
