package pl.damreboot.ownledger.items.internal;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pl.damreboot.ownledger.items.api.ItemNames;
import pl.damreboot.ownledger.shared.SpaceId;

@Component
class ItemNamesAdapter implements ItemNames {

    private final Items items;

    ItemNamesAdapter(Items items) {
        this.items = items;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> names(SpaceId spaceId, Collection<UUID> itemIds) {
        if (itemIds.isEmpty()) {
            return Map.of();
        }
        return items.findBySpaceIdAndIdIn(spaceId, itemIds).stream().collect(Collectors.toMap(Item::id, Item::name));
    }
}
