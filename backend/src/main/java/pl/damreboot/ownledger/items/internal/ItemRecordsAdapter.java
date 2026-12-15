package pl.damreboot.ownledger.items.internal;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import pl.damreboot.ownledger.items.api.ItemRecords;
import pl.damreboot.ownledger.shared.SpaceId;

@Component
class ItemRecordsAdapter implements ItemRecords {

    private final ItemService service;

    ItemRecordsAdapter(ItemService service) {
        this.service = service;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ItemRecord> records(SpaceId spaceId, Collection<UUID> itemIds) {
        return service.details(spaceId, itemIds).stream()
                .map(d -> new ItemRecord(
                        d.id(),
                        d.name(),
                        d.category().name(),
                        d.purchasedOn(),
                        d.price(),
                        d.currency(),
                        d.document() == null ? null : d.document().id(),
                        d.serialNumber(),
                        d.notes(),
                        d.costs().paid(),
                        d.costs().value(),
                        d.costs().perYear(),
                        d.disposedOn(),
                        d.salePrice(),
                        d.expenses().stream()
                                .map(e -> new Spent(
                                        e.spentOn(),
                                        e.category().name(),
                                        e.amount(),
                                        e.description(),
                                        e.document() == null
                                                ? null
                                                : e.document().id()))
                                .toList()))
                .toList();
    }
}
