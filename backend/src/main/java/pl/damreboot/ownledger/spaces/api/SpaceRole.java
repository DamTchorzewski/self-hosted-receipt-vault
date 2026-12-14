package pl.damreboot.ownledger.spaces.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The least role a member needs for an endpoint under {@code /api/spaces/{spaceId}/**}. Every such endpoint must carry
 * it: a request from someone who is not a member answers 404 (the space's existence is not revealed), a member with a
 * lower role gets 403. An endpoint without it requires {@link Role#OWNER} (fail closed), and {@code SpaceIsolationIT}
 * checks every one of them for every role.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface SpaceRole {
    Role value();
}
