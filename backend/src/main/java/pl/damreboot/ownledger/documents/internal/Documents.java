package pl.damreboot.ownledger.documents.internal;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import pl.damreboot.ownledger.shared.SpaceId;

/** Every query names the space (ArchitectureTest); the lists and search are in {@link DocumentSearch}. */
interface Documents extends Repository<Document, UUID> {

    Document save(Document document);

    Optional<Document> findByIdAndSpaceId(UUID id, SpaceId spaceId);

    Optional<Document> findBySpaceIdAndSha256(SpaceId spaceId, String sha256);

    void delete(Document document);
}
