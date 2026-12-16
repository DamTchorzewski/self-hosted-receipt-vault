package pl.damreboot.ownledger.documents.internal;

/** A document's row is gone; its blobs (everything under the prefix) go after the commit. */
record DocumentDeleted(String blobPrefix) {}
