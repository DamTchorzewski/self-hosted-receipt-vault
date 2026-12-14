package pl.damreboot.ownledger.spaces.internal;

import java.io.Serializable;
import java.util.UUID;

/**
 * The principal of every authentication (password, OIDC, API token): only the account id, so a renamed account or a
 * changed role is seen on the next request. Kept in the session, hence {@link Serializable}.
 *
 * @param tokenId the API token the request was signed with; {@code null} for a browser session
 */
record SignedInUser(
        UUID userId, @org.jspecify.annotations.Nullable UUID tokenId) implements Serializable {

    static SignedInUser session(UUID userId) {
        return new SignedInUser(userId, null);
    }

    /** The name Spring Security and Spring Session index a session by ({@code principal_name}). */
    @Override
    public String toString() {
        return userId.toString();
    }
}
