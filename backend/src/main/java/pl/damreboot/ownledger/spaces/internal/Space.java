package pl.damreboot.ownledger.spaces.internal;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import pl.damreboot.ownledger.shared.Ids;
import pl.damreboot.ownledger.shared.SpaceId;

@Entity
@Table(name = "space")
class Space {

    @Id
    private UUID id;

    private String name;

    private String currency;

    @jakarta.persistence.Column(name = "created_at")
    private Instant createdAt;

    @SuppressWarnings("NullAway.Init")
    protected Space() {}

    Space(String name, String currency, Instant now) {
        this.id = Ids.newId();
        this.name = name.strip();
        this.currency = currency;
        this.createdAt = now;
    }

    SpaceId spaceId() {
        return new SpaceId(id);
    }

    UUID id() {
        return id;
    }

    String name() {
        return name;
    }

    String currency() {
        return currency;
    }

    void rename(String name) {
        this.name = name.strip();
    }

    void changeCurrency(String currency) {
        this.currency = currency;
    }
}
