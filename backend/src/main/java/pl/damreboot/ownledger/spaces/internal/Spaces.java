package pl.damreboot.ownledger.spaces.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface Spaces extends Repository<Space, UUID> {

    Space save(Space space);

    Optional<Space> findById(UUID id);

    List<Space> findByIdIn(List<UUID> ids);

    void delete(Space space);
}
