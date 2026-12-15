package pl.damreboot.ownledger.items.internal;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import pl.damreboot.ownledger.shared.SpaceId;

interface Expenses extends Repository<Expense, UUID> {

    Expense save(Expense expense);

    void delete(Expense expense);

    Optional<Expense> findByIdAndItemIdAndSpaceId(UUID id, UUID itemId, SpaceId spaceId);

    List<Expense> findBySpaceIdAndItemIdOrderBySpentOnDesc(SpaceId spaceId, UUID itemId);

    List<Expense> findBySpaceIdAndItemIdIn(SpaceId spaceId, Collection<UUID> itemIds);

    List<Expense> findBySpaceIdAndDocumentId(SpaceId spaceId, UUID documentId);
}
