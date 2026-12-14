/**
 * Accounts, spaces, memberships and roles; authentication (password, OIDC, API tokens) and the check that every request
 * to {@code /api/spaces/{spaceId}/**} comes from a member with a sufficient role.
 */
@NullMarked
@ApplicationModule(displayName = "Spaces")
package pl.damreboot.ownledger.spaces;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
