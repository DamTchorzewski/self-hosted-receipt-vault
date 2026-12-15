package pl.damreboot.ownledger.exports.internal;

/** What an export is for: a warranty claim with the seller or maker, or selling the item on. */
enum Purpose {
    /** Proof of purchase, serial number, the warranty terms and where each stands. */
    CLAIM,
    /** The purchase, the care it had, the warranty left and an estimate of its value today. */
    SALE
}
