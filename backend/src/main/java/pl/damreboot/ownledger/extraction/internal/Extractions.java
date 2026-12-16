package pl.damreboot.ownledger.extraction.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.repository.Repository;
import pl.damreboot.ownledger.shared.SpaceId;

/** Every query names the space (ArchitectureTest). */
interface Extractions extends Repository<Extraction, UUID> {

    Extraction save(Extraction extraction);

    Optional<Extraction> findByDocumentIdAndSpaceId(UUID documentId, SpaceId spaceId);

    List<Extraction> findBySpaceIdAndStatusOrderByExtractedAtDesc(
            SpaceId spaceId, Extraction.Status status, Limit limit);

    long countBySpaceIdAndStatus(SpaceId spaceId, Extraction.Status status);
}
