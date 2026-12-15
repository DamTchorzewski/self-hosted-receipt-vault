package pl.damreboot.ownledger.warranties.internal;

import java.time.Clock;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import pl.damreboot.ownledger.extraction.api.ExtractionConfirmed;
import pl.damreboot.ownledger.warranties.api.CoverageKind;

/**
 * A confirmed document with a warranty period and a date becomes a warranty, from that date for that many months, named
 * after the product (or the shop). Confirming it again updates that warranty, unless a member has changed it since; a
 * confirmation without a warranty period leaves an existing one alone.
 */
@Component
class ReceiptWarranties {

    private final Coverages coverages;
    private final Clock clock;

    ReceiptWarranties(Coverages coverages, Clock clock) {
        this.coverages = coverages;
        this.clock = clock;
    }

    @ApplicationModuleListener
    void on(ExtractionConfirmed confirmed) {
        var details = confirmed.details();
        var months = details.warrantyMonths();
        var date = details.date();
        if (months == null || months <= 0 || date == null) {
            return;
        }
        var title = details.product() != null
                ? details.product()
                : details.vendor() != null ? "Purchase at " + details.vendor() : "Warranty";
        var wanted = new Coverage.Details(
                CoverageKind.WARRANTY,
                title.length() > 200 ? title.substring(0, 200) : title,
                null,
                confirmed.documentId(),
                date,
                date.plusMonths(months),
                null,
                details.vendor(),
                null);
        var existing = coverages.findBySpaceIdAndDocumentIdAndKindAndSource(
                confirmed.spaceId(), confirmed.documentId(), CoverageKind.WARRANTY, Coverage.Source.RECEIPT);
        if (existing.isPresent()) {
            existing.get().change(wanted, clock.instant());
            coverages.save(existing.get());
        } else {
            coverages.save(new Coverage(confirmed.spaceId(), wanted, Coverage.Source.RECEIPT, clock.instant()));
        }
    }
}
