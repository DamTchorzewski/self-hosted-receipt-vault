package pl.damreboot.ownledger.extraction.internal;

import org.jspecify.annotations.Nullable;

/** One bought line; numbers in the {@link Finding} format ({@code 649.00}, {@code 41.23}). */
record Line(
        String name,
        @Nullable String quantity,
        @Nullable String unitPrice,
        @Nullable String amount) {}
