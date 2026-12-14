package pl.damreboot.ownledger.system.api;

/**
 * What the web app needs to know about the instance before anyone signs in.
 *
 * @param name the product name
 * @param version the running version (from {@code gradle.properties})
 */
public record SystemInfo(String name, String version) {}
