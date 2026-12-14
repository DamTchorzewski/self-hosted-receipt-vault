package pl.damreboot.ownledger.spaces.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;
import pl.damreboot.ownledger.spaces.api.Role;

@Entity
@Table(name = "membership")
class Membership {

    @EmbeddedId
    private Key key;

    @Enumerated(EnumType.STRING)
    private Role role;

    @Column(name = "joined_at")
    private Instant joinedAt;

    @SuppressWarnings("NullAway.Init")
    protected Membership() {}

    Membership(UUID spaceId, UUID userId, Role role, Instant now) {
        this.key = new Key(spaceId, userId);
        this.role = role;
        this.joinedAt = now;
    }

    UUID spaceId() {
        return key.spaceId();
    }

    UUID userId() {
        return key.userId();
    }

    Role role() {
        return role;
    }

    Instant joinedAt() {
        return joinedAt;
    }

    void changeRole(Role role) {
        this.role = role;
    }

    @Embeddable
    record Key(
            @Column(name = "space_id") UUID spaceId,
            @Column(name = "user_id") UUID userId) implements Serializable {}
}
