package pl.damreboot.ownledger.spaces.internal;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;

/** The {@link SignedInUser} of the current request. */
final class CurrentUsers {

    private CurrentUsers() {}

    static SignedInUser signedIn() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof SignedInUser user) {
            return user;
        }
        throw Problems.of(HttpStatus.UNAUTHORIZED, "unauthenticated", "Sign in first.");
    }
}
