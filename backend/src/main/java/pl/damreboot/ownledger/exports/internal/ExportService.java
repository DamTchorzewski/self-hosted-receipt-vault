package pl.damreboot.ownledger.exports.internal;

import java.io.IOException;
import java.io.OutputStream;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Service;
import org.springframework.web.ErrorResponseException;
import pl.damreboot.ownledger.documents.api.DocumentContents;
import pl.damreboot.ownledger.items.api.ItemRecords;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.warranties.api.ItemCoverages;

/** Gathers the items of an export with their coverages and files, and writes the PDF or the ZIP. */
@Service
class ExportService {

    static final int MAX_ITEMS = 50;

    private final ItemRecords items;
    private final ItemCoverages coverages;
    private final DocumentContents documents;
    private final Clock clock;

    ExportService(ItemRecords items, ItemCoverages coverages, DocumentContents documents, Clock clock) {
        this.items = items;
        this.coverages = coverages;
        this.documents = documents;
        this.clock = clock;
    }

    /** The bundle of these items of the space; a problem when none of them is there. */
    Bundle bundle(SpaceId spaceId, List<UUID> itemIds, Purpose purpose) {
        var wanted = new LinkedHashSet<>(itemIds);
        if (wanted.isEmpty() || wanted.size() > MAX_ITEMS) {
            throw problem(
                    HttpStatus.BAD_REQUEST, "invalid-export", "Choose from 1 to " + MAX_ITEMS + " items to export.");
        }
        var records = items.records(spaceId, wanted);
        if (records.size() != wanted.size()) {
            throw problem(HttpStatus.NOT_FOUND, "item-not-found", "There is no such item in this space.");
        }
        var dated = coverages.ofItems(spaceId, wanted);
        // Files in the order the PDF names them: each item's receipt, its coverages' terms, its expenses' documents.
        var ids = new LinkedHashSet<UUID>();
        for (var item : records) {
            add(ids, item.documentId());
            dated.stream().filter(c -> c.itemId().equals(item.id())).forEach(c -> add(ids, c.documentId()));
            item.expenses().forEach(e -> add(ids, e.documentId()));
        }
        var files = new ArrayList<Bundle.File>();
        for (var id : ids) {
            var original = documents.original(spaceId, id);
            if (original.isEmpty()) {
                continue;
            }
            var o = original.get();
            var path = "documents/%02d-%s".formatted(files.size() + 1, safeName(o.fileName()));
            files.add(new Bundle.File(id, o.title(), path, o.contentType(), o.sizeBytes()));
        }
        return new Bundle(purpose, LocalDate.now(clock), records, dated, files);
    }

    void writePdf(Bundle bundle, OutputStream out) {
        SummaryPdf.write(bundle, out);
    }

    /** {@code summary.pdf} first, then every file under {@code documents/}. */
    void writeZip(SpaceId spaceId, Bundle bundle, OutputStream out) throws IOException {
        try (var zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("summary.pdf"));
            SummaryPdf.write(bundle, zip);
            zip.closeEntry();
            for (var file : bundle.files()) {
                var original = documents.original(spaceId, file.documentId());
                if (original.isEmpty()) {
                    continue;
                }
                zip.putNextEntry(new ZipEntry(file.path()));
                try (var in = original.get().open().open()) {
                    in.transferTo(zip);
                }
                zip.closeEntry();
            }
        }
    }

    /** A name for the download: {@code warranty-claim-laptop-corvo-14-2026-12-15}. */
    static String downloadName(Bundle bundle) {
        var what = bundle.items().size() == 1
                ? slug(bundle.items().getFirst().name())
                : bundle.items().size() + "-items";
        var kind = bundle.purpose() == Purpose.CLAIM ? "warranty-claim" : "sale";
        return kind + "-" + what + "-" + bundle.today();
    }

    /** Letters, digits, dots, dashes and underscores only, accents taken off; never empty. */
    static String safeName(String name) {
        var plain = Normalizer.normalize(name.replace('ł', 'l').replace('Ł', 'L'), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z0-9._-]+", "-")
                .replaceAll("-{2,}", "-")
                .replaceAll("-+\\.", ".")
                .replaceAll("^[-.]+|-+$", "");
        if (plain.length() > 80) {
            plain = plain.substring(plain.length() - 80);
        }
        return plain.isEmpty() ? "document" : plain;
    }

    static String slug(String text) {
        var slug = safeName(text).toLowerCase(Locale.ROOT).replace('.', '-').replace('_', '-');
        return slug.length() > 40 ? slug.substring(0, 40) : slug;
    }

    private static void add(Set<UUID> ids, @Nullable UUID id) {
        if (id != null) {
            ids.add(id);
        }
    }

    private static ErrorResponseException problem(HttpStatus status, String code, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return new ErrorResponseException(status, problem, null);
    }
}
