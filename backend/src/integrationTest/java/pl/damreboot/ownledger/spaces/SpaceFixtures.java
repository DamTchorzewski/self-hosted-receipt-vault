package pl.damreboot.ownledger.spaces;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Accounts, spaces and API tokens written straight to the database, so a test can set up dozens of them without paying
 * for an Argon2 hash or a sign-in each.
 */
public final class SpaceFixtures {

    private final JdbcTemplate jdbc;

    public SpaceFixtures(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** A user without a password, signed in by the returned API token. */
    public Caller user(String name) {
        var id = UUID.randomUUID();
        jdbc.update(
                "insert into user_account (id, email, display_name, created_at) values (?, ?, ?, ?)",
                id,
                name.toLowerCase(java.util.Locale.ROOT) + "-" + id + "@example.test",
                name,
                now());
        var secret = "olt_test" + UUID.randomUUID().toString().replace("-", "");
        jdbc.update(
                "insert into api_token (id, user_id, name, token_hash, prefix, created_at) values (?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(),
                id,
                "test",
                sha256(secret),
                secret.substring(0, 10),
                now());
        return new Caller(id, secret);
    }

    public UUID space(String name, Caller owner) {
        var id = UUID.randomUUID();
        jdbc.update("insert into space (id, name, currency, created_at) values (?, ?, 'PLN', ?)", id, name, now());
        member(id, owner, "OWNER");
        return id;
    }

    public void member(UUID spaceId, Caller caller, String role) {
        jdbc.update(
                "insert into membership (space_id, user_id, role, joined_at) values (?, ?, ?, ?)",
                spaceId,
                caller.id(),
                role,
                now());
    }

    public record Caller(UUID id, String token) {
        public String bearer() {
            return "Bearer " + token;
        }
    }

    private static Timestamp now() {
        return Timestamp.from(Instant.now());
    }

    static String sha256(String value) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
