package pl.damreboot.ownledger.documents.internal;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * Where the lines of a PDF's first page are, from its text layer: boxes in points from the top left of the page, the
 * same frame as the thumbnail, so a born-digital invoice has its lines marked like a scan.
 */
final class PdfLayout {

    private PdfLayout() {}

    static OcrLayout firstPage(PDDocument pdf) throws IOException {
        var box = pdf.getPage(0).getCropBox();
        var stripper = new LineStripper();
        stripper.setStartPage(1);
        stripper.setEndPage(1);
        stripper.setSortByPosition(true);
        var text = stripper.getText(pdf);
        return new OcrLayout(
                text.strip(), Math.round(box.getWidth()), Math.round(box.getHeight()), List.copyOf(stripper.lines));
    }

    private static final class LineStripper extends PDFTextStripper {

        final List<OcrLayout.ScanLine> lines = new ArrayList<>();
        private final StringBuilder current = new StringBuilder();
        private float left = Float.MAX_VALUE;
        private float top = Float.MAX_VALUE;
        private float right;
        private float bottom;

        LineStripper() {
            super();
        }

        @Override
        protected void writeString(String text, List<TextPosition> positions) throws IOException {
            if (!current.isEmpty()) {
                current.append(' ');
            }
            current.append(text);
            for (var p : positions) {
                left = Math.min(left, p.getXDirAdj());
                right = Math.max(right, p.getXDirAdj() + p.getWidthDirAdj());
                top = Math.min(top, p.getYDirAdj() - p.getHeightDir());
                bottom = Math.max(bottom, p.getYDirAdj());
            }
            super.writeString(text, positions);
        }

        @Override
        protected void writeLineSeparator() throws IOException {
            finish();
            super.writeLineSeparator();
        }

        @Override
        protected void writePageEnd() throws IOException {
            finish();
            super.writePageEnd();
        }

        private void finish() {
            var text = current.toString().strip();
            if (!text.isEmpty() && right > left) {
                // a little room above and below, as the height of a glyph leaves out accents and descenders
                var pad = (bottom - top) * 0.25f;
                lines.add(new OcrLayout.ScanLine(
                        text,
                        Math.round(left),
                        Math.round(top - pad),
                        Math.round(right - left),
                        Math.round(bottom - top + 2 * pad)));
            }
            current.setLength(0);
            left = Float.MAX_VALUE;
            top = Float.MAX_VALUE;
            right = 0;
            bottom = 0;
        }
    }
}
