package pl.damreboot.ownledger.spaces.api;

import java.util.UUID;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * The space of the current request and the caller's role in it, after the membership check. Declare it as a parameter
 * of a controller method under {@code /api/spaces/{spaceId}/**} to receive it.
 */
public record SpaceContext(SpaceId spaceId, UUID userId, Role role) {

    public boolean can(Role required) {
        return role.includes(required);
    }
}
