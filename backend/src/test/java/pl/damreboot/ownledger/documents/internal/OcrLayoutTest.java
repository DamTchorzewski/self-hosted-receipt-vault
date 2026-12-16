package pl.damreboot.ownledger.documents.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OcrLayoutTest {

    /** Tesseract 5 TSV of a receipt photo, cut down: two lines in one paragraph, one in the next, and a speck. */
    private static final String TSV = """
            level\tpage_num\tblock_num\tpar_num\tline_num\tword_num\tleft\ttop\twidth\theight\tconf\ttext
            1\t1\t0\t0\t0\t0\t0\t0\t800\t1200\t-1\t
            2\t1\t1\t0\t0\t0\t40\t30\t700\t120\t-1\t
            3\t1\t1\t1\t0\t0\t40\t30\t700\t80\t-1\t
            4\t1\t1\t1\t1\t0\t40\t30\t500\t30\t-1\t
            5\t1\t1\t1\t1\t1\t40\t30\t200\t30\t96.1\tSKLEP
            5\t1\t1\t1\t1\t2\t260\t32\t280\t28\t95.0\tŻURAW
            4\t1\t1\t1\t2\t0\t40\t80\t300\t30\t-1\t
            5\t1\t1\t1\t2\t1\t40\t80\t300\t30\t91.3\tNIP 525-000-00-00
            5\t1\t1\t1\t2\t2\t700\t90\t6\t6\t3.0\t.
            3\t1\t1\t2\t0\t0\t40\t400\t600\t40\t-1\t
            4\t1\t1\t2\t1\t0\t40\t400\t600\t40\t-1\t
            5\t1\t1\t2\t1\t1\t40\t400\t250\t40\t88.0\tSUMA
            5\t1\t1\t2\t1\t2\t480\t402\t160\t38\t90.0\t129,99
            """;

    @Test
    void textAndLineBoxesComeFromTheTsv() {
        var layout = OcrLayout.parse(TSV);
        assertThat(layout.text()).isEqualTo("SKLEP ŻURAW\nNIP 525-000-00-00\n\nSUMA 129,99");
        assertThat(layout.width()).isEqualTo(800);
        assertThat(layout.height()).isEqualTo(1200);
        assertThat(layout.lines())
                .containsExactly(
                        new OcrLayout.ScanLine("SKLEP ŻURAW", 40, 30, 500, 30),
                        new OcrLayout.ScanLine("NIP 525-000-00-00", 40, 80, 300, 30),
                        new OcrLayout.ScanLine("SUMA 129,99", 40, 400, 600, 40));
    }

    @Test
    void anEmptyPageHasNoLines() {
        var layout = OcrLayout.parse("level\tpage_num\n1\t1\t0\t0\t0\t0\t0\t0\t10\t10\t-1\t\n");
        assertThat(layout.text()).isEmpty();
        assertThat(layout.lines()).isEmpty();
        assertThat(Layouts.write(layout)).isNull();
    }
}
