package pl.damreboot.ownledger.spaces.api;

import java.util.List;
import java.util.Optional;
import pl.damreboot.ownledger.shared.SpaceId;

/** Read-only facts about spaces for other modules (for example, whom to remind). */
public interface SpaceDirectory {

    /** The members of a space with their e-mail addresses and roles. */
    List<Member> members(SpaceId spaceId);

    /** The currency amounts in the space default to (ISO 4217). */
    Optional<String> currency(SpaceId spaceId);

    /** Whether this account administers the instance (the first account; it may read the server's log). */
    boolean instanceAdmin(java.util.UUID userId);

    record Member(java.util.UUID userId, String email, String displayName, Role role) {}
}
