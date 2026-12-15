package pl.damreboot.ownledger.documents.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** The stored form of a page's lines: JSON in the {@code layout} column, read back for the document page. */
final class Layouts {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /**
     * The lines of the first page, in the frame of an image {@code width} by {@code height}.
     *
     * @param lines each line's text and box
     */
    record Layout(int width, int height, List<OcrLayout.ScanLine> lines) {}

    private Layouts() {}

    static @Nullable String write(@Nullable OcrLayout layout) {
        if (layout == null || layout.lines().isEmpty() || layout.width() <= 0 || layout.height() <= 0) {
            return null;
        }
        return JSON.writeValueAsString(new Layout(layout.width(), layout.height(), layout.lines()));
    }

    static @Nullable Layout read(@Nullable String json) {
        if (json == null) {
            return null;
        }
        try {
            return JSON.readValue(json, Layout.class);
        } catch (JacksonException e) {
            return null;
        }
    }
}
