package pl.damreboot.ownledger.spaces.internal;

import java.util.Optional;
import org.springframework.data.repository.Repository;

interface OidcIdentities extends Repository<OidcIdentity, OidcIdentity.Key> {

    OidcIdentity save(OidcIdentity identity);

    Optional<OidcIdentity> findById(OidcIdentity.Key key);
}
