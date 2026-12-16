package pl.damreboot.ownledger.system.api;

/**
 * An optional part of the instance (OCR, the local AI) that reports whether it works; shown in the web app's header.
 */
public interface Capability {

    CapabilityStatus status();
}
