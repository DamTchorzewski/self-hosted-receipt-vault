package pl.damreboot.ownledger.system.api;

import java.util.List;

/**
 * What the web app needs to know about the instance before anyone signs in.
 *
 * @param name the product name
 * @param version the running version (from {@code gradle.properties})
 * @param capabilities the optional parts and whether they work (OCR, the local AI)
 */
public record SystemInfo(String name, String version, List<CapabilityStatus> capabilities) {}
