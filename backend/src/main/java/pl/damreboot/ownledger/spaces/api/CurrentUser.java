package pl.damreboot.ownledger.spaces.api;

import java.io.Serializable;
import java.util.UUID;

/**
 * The signed-in user, whatever way they signed in (password, OIDC or API token). Declare it as a parameter of a
 * controller method to receive it.
 */
public record CurrentUser(UUID id, String email, String displayName) implements Serializable {}
