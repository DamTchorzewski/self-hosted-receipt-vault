/**
 * The things a space owns: each item collects its purchase and what it costs afterwards (upgrades, service, parts,
 * insurance, energy), and shows its cost of owning per month and year and its value after depreciation (ADR 0009).
 */
@NullMarked
@ApplicationModule(displayName = "Items")
package pl.damreboot.ownledger.items;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
