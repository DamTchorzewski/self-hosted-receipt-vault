package pl.damreboot.ownledger.items.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import pl.damreboot.ownledger.shared.SpaceId;

/** The names of a space's items, for modules that link to them (a warranty of an item). */
public interface ItemNames {

    /** The names of the items of a space among {@code itemIds}; missing ones are left out. */
    Map<UUID, String> names(SpaceId spaceId, Collection<UUID> itemIds);
}
