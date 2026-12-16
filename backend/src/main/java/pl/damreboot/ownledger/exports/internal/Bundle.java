package pl.damreboot.ownledger.exports.internal;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import pl.damreboot.ownledger.items.api.ItemRecords.ItemRecord;
import pl.damreboot.ownledger.warranties.api.ItemCoverages.ItemCoverage;

/**
 * Everything one export holds: the items, their coverages and the files they name, each with the path it has in the
 * ZIP. Pure data, so the PDF can be rendered and checked without a database.
 */
record Bundle(
        Purpose purpose, LocalDate today, List<ItemRecord> items, List<ItemCoverage> coverages, List<File> files) {

    /**
     * A document named by an item, an expense or a coverage.
     *
     * @param path where it is in the ZIP, e.g. {@code documents/01-receipt.pdf}
     */
    record File(UUID documentId, String title, String path, String contentType, long sizeBytes) {}

    @Nullable File file(@Nullable UUID documentId) {
        if (documentId == null) {
            return null;
        }
        return files.stream()
                .filter(f -> f.documentId().equals(documentId))
                .findFirst()
                .orElse(null);
    }

    List<ItemCoverage> coveragesOf(UUID itemId) {
        return coverages.stream().filter(c -> c.itemId().equals(itemId)).toList();
    }
}
