package pl.damreboot.ownledger.extraction.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.shared.SpaceId;

/**
 * A member confirmed (or corrected) the details of a document; items (M4) and warranties (M5) start from here.
 * Published in the transaction that stores the confirmation.
 */
public record ExtractionConfirmed(SpaceId spaceId, UUID documentId, Details details) {

    /** The details as confirmed; any of them may be unknown. */
    public record Details(
            @Nullable String vendor,
            @Nullable String taxId,
            @Nullable String number,
            @Nullable LocalDate date,
            @Nullable BigDecimal total,
            @Nullable String currency,
            @Nullable BigDecimal vat,
            @Nullable Integer warrantyMonths,
            @Nullable String product,
            @Nullable String serialNumber,
            List<Line> lines) {}

    /** One bought line. */
    public record Line(
            String name,
            @Nullable BigDecimal quantity,
            @Nullable BigDecimal unitPrice,
            @Nullable BigDecimal amount) {}
}
