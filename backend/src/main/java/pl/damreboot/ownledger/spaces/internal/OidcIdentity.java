package pl.damreboot.ownledger.spaces.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "oidc_identity")
class OidcIdentity {

    @EmbeddedId
    private Key key;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "created_at")
    private Instant createdAt;

    @SuppressWarnings("NullAway.Init")
    protected OidcIdentity() {}

    OidcIdentity(String issuer, String subject, UUID userId, Instant now) {
        this.key = new Key(issuer, subject);
        this.userId = userId;
        this.createdAt = now;
    }

    Key key() {
        return key;
    }

    UUID userId() {
        return userId;
    }

    @Embeddable
    record Key(String issuer, String subject) implements Serializable {}
}
