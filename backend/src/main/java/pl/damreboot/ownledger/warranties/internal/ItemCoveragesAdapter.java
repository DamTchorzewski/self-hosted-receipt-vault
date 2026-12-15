package pl.damreboot.ownledger.warranties.internal;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.warranties.api.ItemCoverages;

@Component
class ItemCoveragesAdapter implements ItemCoverages {

    private final Coverages coverages;

    ItemCoveragesAdapter(Coverages coverages) {
        this.coverages = coverages;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ItemCoverage> ofItems(SpaceId spaceId, Collection<UUID> itemIds) {
        if (itemIds.isEmpty()) {
            return List.of();
        }
        return coverages.findBySpaceIdAndItemIdIn(spaceId, itemIds).stream()
                .map(c -> new ItemCoverage(
                        Objects.requireNonNull(c.itemId()),
                        c.kind(),
                        c.title(),
                        c.startsOn(),
                        c.endsOn(),
                        c.details().provider(),
                        c.details().notes(),
                        c.documentId()))
                .sorted(Comparator.comparing(ItemCoverage::itemId).thenComparing(ItemCoverage::endsOn))
                .toList();
    }
}
