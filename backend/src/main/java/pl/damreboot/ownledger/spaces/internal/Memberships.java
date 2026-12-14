package pl.damreboot.ownledger.spaces.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** The spaces module may read across spaces (memberships); other modules' repositories take a SpaceId. */
interface Memberships extends Repository<Membership, Membership.Key> {

    Membership save(Membership membership);

    Optional<Membership> findById(Membership.Key key);

    @Query("select m from Membership m where m.key.userId = :userId")
    List<Membership> findByUser(UUID userId);

    @Query("select m from Membership m where m.key.spaceId = :spaceId order by m.joinedAt")
    List<Membership> findBySpace(UUID spaceId);

    @Query("select count(m) from Membership m where m.key.spaceId = :spaceId and m.role = 'OWNER'")
    long countOwners(UUID spaceId);

    void delete(Membership membership);
}
