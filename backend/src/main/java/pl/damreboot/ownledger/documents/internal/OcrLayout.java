package pl.damreboot.ownledger.documents.internal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What Tesseract read and where, from its TSV output: the text as plain {@code tesseract} would print it (words of a
 * line joined by spaces, lines by a newline, paragraphs by an empty line) and a box around each line, in pixels of the
 * image that was read. Pure.
 */
record OcrLayout(String text, int width, int height, List<ScanLine> lines) {

    /** A line of text and the box around it. */
    record ScanLine(String text, int x, int y, int w, int h) {}

    /** Below this confidence a lone word is noise (a speck, a fold), not text. */
    private static final double NOISE = 10;

    static OcrLayout parse(String tsv) {
        var width = 0;
        var height = 0;
        // (block, paragraph, line) -> words, in reading order
        var lines = new TreeMap<Key, List<Word>>();
        for (var row : tsv.split("\\R", -1)) {
            var cells = row.split("\t", -1);
            if (cells.length < 12 || !isNumber(cells[0])) {
                continue; // the header, an empty line
            }
            var level = Integer.parseInt(cells[0]);
            if (level == 1) {
                width = Integer.parseInt(cells[8]);
                height = Integer.parseInt(cells[9]);
                continue;
            }
            if (level != 5) {
                continue;
            }
            var text = cells[11].strip();
            var confidence = parseDouble(cells[10]);
            if (text.isEmpty() || (confidence >= 0 && confidence < NOISE && text.length() < 2)) {
                continue;
            }
            var key = new Key(
                    Integer.parseInt(cells[1]),
                    Integer.parseInt(cells[2]),
                    Integer.parseInt(cells[3]),
                    Integer.parseInt(cells[4]));
            lines.computeIfAbsent(key, k -> new ArrayList<>())
                    .add(new Word(
                            text,
                            Integer.parseInt(cells[6]),
                            Integer.parseInt(cells[7]),
                            Integer.parseInt(cells[8]),
                            Integer.parseInt(cells[9])));
        }
        var text = new StringBuilder();
        var boxes = new ArrayList<ScanLine>();
        Key previous = null;
        for (Map.Entry<Key, List<Word>> entry : lines.entrySet()) {
            var key = entry.getKey();
            var words = entry.getValue();
            if (previous != null) {
                var newParagraph = previous.page() != key.page()
                        || previous.block() != key.block()
                        || previous.paragraph() != key.paragraph();
                text.append(newParagraph ? "\n\n" : "\n");
            }
            var line = String.join(" ", words.stream().map(Word::text).toList());
            text.append(line);
            int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE, right = 0, bottom = 0;
            for (var word : words) {
                left = Math.min(left, word.x());
                top = Math.min(top, word.y());
                right = Math.max(right, word.x() + word.w());
                bottom = Math.max(bottom, word.y() + word.h());
            }
            boxes.add(new ScanLine(line, left, top, right - left, bottom - top));
            previous = key;
        }
        return new OcrLayout(text.toString(), width, height, List.copyOf(boxes));
    }

    private record Key(int page, int block, int paragraph, int line) implements Comparable<Key> {

        @Override
        public int compareTo(Key other) {
            var byPage = Integer.compare(page, other.page);
            if (byPage != 0) {
                return byPage;
            }
            var byBlock = Integer.compare(block, other.block);
            if (byBlock != 0) {
                return byBlock;
            }
            var byParagraph = Integer.compare(paragraph, other.paragraph);
            return byParagraph != 0 ? byParagraph : Integer.compare(line, other.line);
        }
    }

    private record Word(String text, int x, int y, int w, int h) {}

    private static boolean isNumber(String text) {
        return !text.isEmpty() && text.chars().allMatch(Character::isDigit);
    }

    private static double parseDouble(String text) {
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
