/**
 * Structured details read from a document's text: shop, tax id, date, total, currency, VAT, lines, warranty. Rules
 * first, then an optional local LLM; every field carries its confidence, source and reason, and the user confirms or
 * corrects them (ADR 0008).
 */
@NullMarked
@ApplicationModule(displayName = "Extraction")
package pl.damreboot.ownledger.extraction;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
