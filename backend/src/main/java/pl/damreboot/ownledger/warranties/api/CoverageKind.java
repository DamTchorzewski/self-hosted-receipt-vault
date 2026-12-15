package pl.damreboot.ownledger.warranties.api;

/** What a coverage period is. */
public enum CoverageKind {
    /** The maker's or seller's warranty (gwarancja). */
    WARRANTY,
    /** The seller's statutory liability for defects (rękojmia, two years in the EU for consumers). */
    STATUTORY,
    INSURANCE,
    /** A due date that comes back, such as a car inspection. */
    INSPECTION,
    /** Recurring service, such as a boiler check. */
    SERVICE
}
