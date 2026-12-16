package pl.damreboot.ownledger.items.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import pl.damreboot.ownledger.shared.SpaceId;

interface Items extends Repository<Item, UUID> {

    Item save(Item item);

    void delete(Item item);

    Optional<Item> findByIdAndSpaceId(UUID id, SpaceId spaceId);

    List<Item> findBySpaceIdOrderByPurchasedOnDesc(SpaceId spaceId);

    List<Item> findBySpaceIdAndDocumentId(SpaceId spaceId, UUID documentId);

    List<Item> findBySpaceIdAndIdIn(SpaceId spaceId, java.util.Collection<UUID> ids);
}
