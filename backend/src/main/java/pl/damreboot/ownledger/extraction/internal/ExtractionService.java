package pl.damreboot.ownledger.extraction.internal;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import pl.damreboot.ownledger.documents.api.DocumentContents;
import pl.damreboot.ownledger.extraction.api.ExtractionConfirmed;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.spaces.api.SpaceContext;

/** Reads the details of documents, keeps them for review and stores what members confirm (ADR 0008). */
@Service
class ExtractionService {

    private static final Logger log = LoggerFactory.getLogger(ExtractionService.class);
    private static final int PAGE_SIDE = 1600;
    private static final int EXAMPLES = 8;

    private final Extractions extractions;
    private final Corrections corrections;
    private final DocumentContents documents;
    private final AiReader ai;
    private final AiProperties aiProperties;
    private final TransactionTemplate transaction;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    ExtractionService(
            Extractions extractions,
            Corrections corrections,
            DocumentContents documents,
            AiReader ai,
            AiProperties aiProperties,
            TransactionTemplate transaction,
            ApplicationEventPublisher events,
            Clock clock) {
        this.extractions = extractions;
        this.corrections = corrections;
        this.documents = documents;
        this.ai = ai;
        this.aiProperties = aiProperties;
        this.transaction = transaction;
        this.events = events;
        this.clock = clock;
    }

    // --- reading ---

    /**
     * Reads one document's details: the rules, the space's memory of corrections, then the local AI if there is one.
     *
     * @param again a member asked for it: replaces details they confirmed before
     * @param attempt 1 for the first run; after {@link ExtractionJob#ATTEMPTS} the extraction is marked failed
     */
    void extract(SpaceId spaceId, UUID documentId, boolean again, int attempt) {
        try {
            read(spaceId, documentId, again);
        } catch (RuntimeException e) {
            if (attempt < ExtractionJob.ATTEMPTS) {
                log.warn("Reading the details of {} failed (attempt {}), retrying later", documentId, attempt, e);
                throw e;
            }
            log.error("Reading the details of {} failed {} times, giving up", documentId, attempt, e);
            transaction.executeWithoutResult(status -> {
                var extraction = extractions
                        .findByDocumentIdAndSpaceId(documentId, spaceId)
                        .orElseGet(() -> new Extraction(spaceId, documentId, clock.instant()));
                extraction.failed("The details could not be read; read them again later.", clock.instant());
                extractions.save(extraction);
            });
        }
    }

    private void read(SpaceId spaceId, UUID documentId, boolean again) {
        var text = documents.text(spaceId, documentId);
        if (text.isEmpty()) {
            return;
        }
        var existing = extractions.findByDocumentIdAndSpaceId(documentId, spaceId);
        if (!again && existing.isPresent() && existing.get().status() == Extraction.Status.CONFIRMED) {
            return;
        }
        var today = LocalDate.now(clock);
        var content = Objects.requireNonNullElse(text.get().content(), "");
        var fields = remember(spaceId, ReceiptRules.read(content, today));
        var method = Extraction.Method.RULES;
        String model = null;
        String note = content.isBlank() ? "The document has no text: fill in its details." : null;
        var picture = aiProperties.images()
                && (text.get().fromOcr() || text.get().contentType().startsWith("image/"));
        if (ai.enabled() && (!content.isBlank() || picture)) {
            try {
                var page = picture
                        ? documents.firstPage(spaceId, documentId, PAGE_SIDE).orElse(null)
                        : null;
                var answer = ai.read(content, page, examples(spaceId));
                fields = Merger.merge(fields, answer, today);
                method = Extraction.Method.RULES_AND_AI;
                model = ai.model();
            } catch (AiReader.AiUnavailable | IOException e) {
                log.warn("The local AI did not read document {}: {}", documentId, e.getMessage());
                note = "The local AI did not answer, so only the rules read these details.";
            }
        }
        var result = fields;
        var how = method;
        var by = model;
        var said = note;
        transaction.executeWithoutResult(status -> {
            var extraction = extractions
                    .findByDocumentIdAndSpaceId(documentId, spaceId)
                    .orElseGet(() -> new Extraction(spaceId, documentId, clock.instant()));
            if (!again && extraction.status() == Extraction.Status.CONFIRMED) {
                return;
            }
            extraction.extracted(result, how, by, said, clock.instant());
            extractions.save(extraction);
        });
    }

    /** A shop the space renamed before, found by its tax id or by the same printed name. */
    private Fields remember(SpaceId spaceId, Fields fields) {
        var vendor = fields.vendor();
        var taxId = fields.taxId();
        Correction known = null;
        if (taxId != null) {
            known = corrections
                    .findFirstBySpaceIdAndFieldAndTaxIdOrderByCreatedAtDesc(spaceId, "vendor", taxId.value())
                    .orElse(null);
        }
        if (known == null && vendor != null) {
            known = corrections
                    .findFirstBySpaceIdAndFieldAndFoundIgnoreCaseOrderByCreatedAtDesc(spaceId, "vendor", vendor.value())
                    .orElse(null);
        }
        if (known == null || (vendor != null && Values.same(vendor.value(), known.corrected()))) {
            return fields;
        }
        var remembered =
                new Finding(known.corrected(), Confidence.HIGH, Source.MEMORY, "You named this shop like this before.");
        return new Fields(
                remembered,
                fields.taxId(),
                fields.number(),
                fields.date(),
                fields.total(),
                fields.currency(),
                fields.vat(),
                fields.warrantyMonths(),
                fields.product(),
                fields.serialNumber(),
                fields.lines());
    }

    private List<AiReader.Example> examples(SpaceId spaceId) {
        return corrections.findBySpaceIdOrderByCreatedAtDesc(spaceId, Limit.of(EXAMPLES)).stream()
                .map(c -> new AiReader.Example(c.field(), c.found(), c.corrected()))
                .toList();
    }

    // --- reading and confirming through the API ---

    /** What the web app shows for one document. */
    record ExtractionView(
            UUID documentId,
            Extraction.Status status,
            Fields fields,
            Confidence lowest,
            Extraction.Method method,
            @Nullable String model,
            @Nullable String note,
            Instant extractedAt,
            @Nullable Instant confirmedAt) {

        static ExtractionView of(Extraction e) {
            return new ExtractionView(
                    e.documentId(),
                    e.status(),
                    e.fields(),
                    e.lowest(),
                    e.method(),
                    e.model(),
                    e.note(),
                    e.extractedAt(),
                    e.confirmedAt());
        }
    }

    @Transactional(readOnly = true)
    ExtractionView get(SpaceContext space, UUID documentId) {
        return extractions
                .findByDocumentIdAndSpaceId(documentId, space.spaceId())
                .map(ExtractionView::of)
                .orElseThrow(Problems::extractionNotFound);
    }

    /** One line as a member confirmed it. */
    record ConfirmedLine(
            String name,
            @Nullable String quantity,
            @Nullable String unitPrice,
            @Nullable String amount) {}

    /** The details as a member confirmed or typed them; a blank field means unknown. */
    record Confirmation(
            @Nullable String vendor,
            @Nullable String taxId,
            @Nullable String number,
            @Nullable String date,
            @Nullable String total,
            @Nullable String currency,
            @Nullable String vat,
            @Nullable Integer warrantyMonths,
            @Nullable String product,
            @Nullable String serialNumber,
            List<ConfirmedLine> lines) {}

    @Transactional
    ExtractionView confirm(SpaceContext space, UUID documentId, Confirmation confirmation) {
        if (documents.text(space.spaceId(), documentId).isEmpty()) {
            throw Problems.documentNotFound();
        }
        var now = clock.instant();
        var extraction = extractions
                .findByDocumentIdAndSpaceId(documentId, space.spaceId())
                .orElseGet(() -> new Extraction(space.spaceId(), documentId, now));
        var before = extraction.fields();
        var taxId = confirmation.taxId() == null
                ? null
                : Values.text(
                        confirmation.taxId().toUpperCase(java.util.Locale.ROOT).replaceAll("[\\s\\-]", ""));
        var changes = new ArrayList<Correction>();
        var after = new Fields(
                confirmed(
                        space,
                        documentId,
                        "vendor",
                        before.vendor(),
                        Values.text(confirmation.vendor()),
                        taxId,
                        changes),
                confirmed(space, documentId, "taxId", before.taxId(), taxId, taxId, changes),
                confirmed(
                        space,
                        documentId,
                        "number",
                        before.number(),
                        Values.text(confirmation.number()),
                        taxId,
                        changes),
                confirmed(space, documentId, "date", before.date(), date(confirmation.date()), taxId, changes),
                confirmed(
                        space,
                        documentId,
                        "total",
                        before.total(),
                        Values.amount(confirmation.total()),
                        taxId,
                        changes),
                confirmed(
                        space,
                        documentId,
                        "currency",
                        before.currency(),
                        Values.currency(confirmation.currency()),
                        taxId,
                        changes),
                confirmed(space, documentId, "vat", before.vat(), Values.amount(confirmation.vat()), taxId, changes),
                confirmed(
                        space,
                        documentId,
                        "warrantyMonths",
                        before.warrantyMonths(),
                        Values.months(confirmation.warrantyMonths()),
                        taxId,
                        changes),
                confirmed(
                        space,
                        documentId,
                        "product",
                        before.product(),
                        Values.text(confirmation.product()),
                        taxId,
                        changes),
                confirmed(
                        space,
                        documentId,
                        "serialNumber",
                        before.serialNumber(),
                        Values.text(confirmation.serialNumber()),
                        taxId,
                        changes),
                lines(before.lines(), confirmation.lines()));
        changes.forEach(corrections::save);
        extraction.confirmed(after, space.userId(), now);
        extractions.save(extraction);
        events.publishEvent(new ExtractionConfirmed(space.spaceId(), documentId, details(after)));
        return ExtractionView.of(extraction);
    }

    private Finding confirmedOrNull(@Nullable Finding before, String value) {
        if (before != null && Values.same(before.value(), value)) {
            return new Finding(value, Confidence.HIGH, before.source(), "Confirmed by you.");
        }
        return new Finding(value, Confidence.HIGH, Source.USER, "Typed by you.");
    }

    private @Nullable Finding confirmed(
            SpaceContext space,
            UUID documentId,
            String field,
            @Nullable Finding before,
            @Nullable String value,
            @Nullable String taxId,
            List<Correction> changes) {
        if (value == null) {
            return null;
        }
        if (before == null || !Values.same(before.value(), value)) {
            changes.add(new Correction(
                    space.spaceId(),
                    documentId,
                    field,
                    before == null ? null : before.value(),
                    value,
                    taxId,
                    clock.instant()));
        }
        return confirmedOrNull(before, value);
    }

    private @Nullable String date(@Nullable String value) {
        var text = Values.text(value);
        if (text == null) {
            return null;
        }
        try {
            return LocalDate.parse(text).toString();
        } catch (DateTimeParseException e) {
            throw Problems.invalidDate(text);
        }
    }

    private static Lines lines(Lines before, List<ConfirmedLine> confirmed) {
        var items = confirmed.stream()
                .filter(line -> Values.text(line.name()) != null)
                .map(line -> new Line(
                        Objects.requireNonNull(Values.text(line.name())),
                        Values.quantity(line.quantity()),
                        Values.amount(line.unitPrice()),
                        Values.amount(line.amount())))
                .toList();
        if (items.isEmpty()) {
            return Lines.none();
        }
        return items.equals(before.items())
                ? new Lines(items, Confidence.HIGH, before.source(), "Confirmed by you.")
                : new Lines(items, Confidence.HIGH, Source.USER, "Typed by you.");
    }

    private static ExtractionConfirmed.Details details(Fields fields) {
        Function<@Nullable Finding, @Nullable BigDecimal> number = f -> f == null ? null : new BigDecimal(f.value());
        return new ExtractionConfirmed.Details(
                value(fields.vendor()),
                value(fields.taxId()),
                value(fields.number()),
                fields.date() == null ? null : LocalDate.parse(fields.date().value()),
                number.apply(fields.total()),
                value(fields.currency()),
                number.apply(fields.vat()),
                fields.warrantyMonths() == null
                        ? null
                        : Integer.valueOf(fields.warrantyMonths().value()),
                value(fields.product()),
                value(fields.serialNumber()),
                fields.lines().items().stream()
                        .map(l -> new ExtractionConfirmed.Line(
                                l.name(),
                                l.quantity() == null ? null : new BigDecimal(l.quantity()),
                                l.unitPrice() == null ? null : new BigDecimal(l.unitPrice()),
                                l.amount() == null ? null : new BigDecimal(l.amount())))
                        .toList());
    }

    private static @Nullable String value(@Nullable Finding finding) {
        return finding == null ? null : finding.value();
    }

    // --- review queue ---

    /** A document whose details wait for a member. */
    record ReviewItem(
            UUID documentId,
            String title,
            @Nullable String vendor,
            @Nullable LocalDate date,
            @Nullable BigDecimal total,
            @Nullable String currency,
            Confidence lowest,
            Instant extractedAt) {}

    record ReviewQueue(List<ReviewItem> items, long total) {}

    @Transactional(readOnly = true)
    ReviewQueue toReview(SpaceContext space, int size) {
        var waiting = extractions.findBySpaceIdAndStatusOrderByExtractedAtDesc(
                space.spaceId(), Extraction.Status.TO_REVIEW, Limit.of(size));
        var titles = documents.titles(
                space.spaceId(), waiting.stream().map(Extraction::documentId).toList());
        var items = waiting.stream()
                .filter(e -> titles.containsKey(e.documentId()))
                .map(e -> new ReviewItem(
                        e.documentId(),
                        titles.getOrDefault(e.documentId(), ""),
                        e.vendor(),
                        e.boughtOn(),
                        e.total(),
                        e.currency(),
                        e.lowest(),
                        e.extractedAt()))
                .toList();
        return new ReviewQueue(
                items, extractions.countBySpaceIdAndStatus(space.spaceId(), Extraction.Status.TO_REVIEW));
    }

    /** Reads the details again; replaces confirmed ones. */
    @Transactional
    void readAgain(SpaceContext space, UUID documentId, ExtractionJob.Starter starter) {
        if (documents.text(space.spaceId(), documentId).isEmpty()) {
            throw Problems.documentNotFound();
        }
        starter.schedule(space.spaceId(), documentId, true);
    }
}
