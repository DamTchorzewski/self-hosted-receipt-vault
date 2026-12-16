package pl.damreboot.ownledger.documents.internal;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

/** Names people see: a title from a file name, tags in one spelling. */
final class Titles {

    static final int MAX_TITLE = 200;
    static final int MAX_TAG = 40;
    static final int MAX_TAGS = 20;

    private Titles() {}

    /** {@code "IMG_2041 paragon-biedronka.JPG"} becomes {@code "IMG_2041 paragon biedronka"}. */
    static String fromFileName(String fileName) {
        var base = fileName.replaceAll("^.*[/\\\\]", "");
        var dot = base.lastIndexOf('.');
        if (dot > 0) {
            base = base.substring(0, dot);
        }
        var title = base.replaceAll("[_\\-]+(?=\\p{L})", " ")
                .replaceAll("\\s+", " ")
                .strip();
        if (title.isEmpty()) {
            title = "Untitled document";
        }
        return title.length() > MAX_TITLE ? title.substring(0, MAX_TITLE).strip() : title;
    }

    /** A file name safe to store and to send back in Content-Disposition: no paths, no control characters. */
    static String safeFileName(String fileName) {
        var base = Normalizer.normalize(fileName.replaceAll("^.*[/\\\\]", ""), Normalizer.Form.NFC)
                .replaceAll("\\p{Cntrl}", "")
                .strip();
        if (base.isEmpty()) {
            return "document";
        }
        return base.length() > 255 ? base.substring(base.length() - 255) : base;
    }

    /** Lower case, single spaces, no duplicates, in the order given. */
    static List<String> tags(List<String> tags) {
        var clean = new LinkedHashSet<String>();
        for (var tag : tags) {
            var value = tag.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
            if (!value.isEmpty()) {
                clean.add(value);
            }
        }
        return new ArrayList<>(clean);
    }
}
