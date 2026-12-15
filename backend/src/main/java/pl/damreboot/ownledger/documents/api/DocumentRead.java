package pl.damreboot.ownledger.documents.api;

import java.util.UUID;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * A document's text is known (from its text layer, OCR, or found to be empty); extraction (M3) starts from here.
 * Published in the transaction that stores the text.
 */
public record DocumentRead(SpaceId spaceId, UUID documentId) {}
