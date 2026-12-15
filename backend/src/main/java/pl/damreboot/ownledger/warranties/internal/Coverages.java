package pl.damreboot.ownledger.warranties.internal;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.warranties.api.CoverageKind;

interface Coverages extends Repository<Coverage, UUID> {

    Coverage save(Coverage coverage);

    void delete(Coverage coverage);

    Optional<Coverage> findByIdAndSpaceId(UUID id, SpaceId spaceId);

    List<Coverage> findBySpaceIdOrderByEndsOnAsc(SpaceId spaceId);

    List<Coverage> findBySpaceIdAndItemIdIn(SpaceId spaceId, Collection<UUID> itemIds);

    Optional<Coverage> findBySpaceIdAndDocumentIdAndKindAndSource(
            SpaceId spaceId, UUID documentId, CoverageKind kind, Coverage.Source source);
}
