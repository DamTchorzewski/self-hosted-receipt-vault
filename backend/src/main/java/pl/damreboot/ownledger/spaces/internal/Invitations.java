package pl.damreboot.ownledger.spaces.internal;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface Invitations extends Repository<Invitation, UUID> {

    Invitation save(Invitation invitation);

    Optional<Invitation> findByTokenHash(String tokenHash);

    @Query("select i from Invitation i where i.spaceId = :spaceId and i.acceptedAt is null and i.expiresAt > :now"
            + " order by i.createdAt desc")
    List<Invitation> findOpen(UUID spaceId, Instant now);

    Optional<Invitation> findByIdAndSpaceId(UUID id, UUID spaceId);

    void delete(Invitation invitation);
}
