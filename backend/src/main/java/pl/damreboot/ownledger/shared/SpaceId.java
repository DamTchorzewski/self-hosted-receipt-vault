package pl.damreboot.ownledger.shared;

import java.io.Serializable;
import java.util.UUID;

/**
 * The space a record belongs to. Every query of space data takes one (docs/architecture.md, "Spaces"), and the ArchUnit
 * rule {@code SpaceScopedRepositoryRule} checks the repositories for it.
 */
public record SpaceId(UUID value) implements Serializable {

    public static SpaceId of(String value) {
        return new SpaceId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
