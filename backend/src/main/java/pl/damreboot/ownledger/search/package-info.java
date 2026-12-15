/**
 * Semantic search: each document is turned into an embedding by the local model and kept in pgvector, so "the drill I
 * bought last spring" finds the invoice of a cordless drill from April; time phrases in English and Polish become a
 * date range (ADR 0011).
 */
@NullMarked
@ApplicationModule(displayName = "Search")
package pl.damreboot.ownledger.search;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
