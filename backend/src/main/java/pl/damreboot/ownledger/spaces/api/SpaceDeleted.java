package pl.damreboot.ownledger.spaces.api;

import pl.damreboot.ownledger.shared.SpaceId;

/**
 * A space was deleted; its rows are gone with it (ON DELETE CASCADE). Published in the deleting transaction, so modules
 * that keep something outside the database (files) clean it up after the commit.
 */
public record SpaceDeleted(SpaceId spaceId) {}
