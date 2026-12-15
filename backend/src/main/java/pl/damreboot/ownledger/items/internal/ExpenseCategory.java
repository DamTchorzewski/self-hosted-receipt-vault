package pl.damreboot.ownledger.items.internal;

/** What an expense of an item paid for; an upgrade adds to the item, the rest is care and running costs. */
enum ExpenseCategory {
    UPGRADE,
    SERVICE,
    PARTS,
    INSURANCE,
    ENERGY,
    OTHER
}
