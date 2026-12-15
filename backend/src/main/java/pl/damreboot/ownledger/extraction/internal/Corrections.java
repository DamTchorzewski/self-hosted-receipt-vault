package pl.damreboot.ownledger.extraction.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.repository.Repository;
import pl.damreboot.ownledger.shared.SpaceId;

/** Every query names the space (ArchitectureTest). */
interface Corrections extends Repository<Correction, UUID> {

    Correction save(Correction correction);

    List<Correction> findBySpaceIdOrderByCreatedAtDesc(SpaceId spaceId, Limit limit);

    Optional<Correction> findFirstBySpaceIdAndFieldAndTaxIdOrderByCreatedAtDesc(
            SpaceId spaceId, String field, String taxId);

    Optional<Correction> findFirstBySpaceIdAndFieldAndFoundIgnoreCaseOrderByCreatedAtDesc(
            SpaceId spaceId, String field, String found);
}
