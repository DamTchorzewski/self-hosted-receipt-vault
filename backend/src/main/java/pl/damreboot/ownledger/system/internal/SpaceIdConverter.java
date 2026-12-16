package pl.damreboot.ownledger.system.internal;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * Stores a {@link SpaceId} as its UUID in every module's entities and repository methods; applied by JPA to the whole
 * persistence unit, so no module depends on it in code.
 */
@Converter(autoApply = true)
class SpaceIdConverter implements AttributeConverter<SpaceId, UUID> {

    @Override
    public @Nullable UUID convertToDatabaseColumn(@Nullable SpaceId spaceId) {
        return spaceId != null ? spaceId.value() : null;
    }

    @Override
    public @Nullable SpaceId convertToEntityAttribute(@Nullable UUID value) {
        return value != null ? new SpaceId(value) : null;
    }
}
