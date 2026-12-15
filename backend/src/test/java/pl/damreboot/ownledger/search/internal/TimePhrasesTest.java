package pl.damreboot.ownledger.search.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TimePhrasesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            the drill I bought last spring      | the drill I bought | 2026-03-01 | 2026-05-31 | spring 2026
            wiertarka kupiona zeszłej wiosny    | wiertarka kupiona  | 2026-03-01 | 2026-05-31 | spring 2026
            last winter boots                   | boots              | 2025-12-01 | 2026-02-28 | winter 2025/26
            this winter tyres                   | tyres              | 2026-12-01 | 2027-02-28 | winter 2026/27
            opony wiosną                        | opony              | 2026-03-01 | 2026-05-31 | spring 2026
            fridge summer 2024                  | fridge             | 2024-06-01 | 2024-08-31 | summer 2024
            lodówka jesienią 2025               | lodówka            | 2025-09-01 | 2025-11-30 | autumn 2025
            laptop in March 2025                | laptop             | 2025-03-01 | 2025-03-31 | March 2025
            laptop w marcu                      | laptop             | 2026-03-01 | 2026-03-31 | March 2026
            telewizor w grudniu                 | telewizor          | 2026-12-01 | 2026-12-31 | December 2026
            phone last December                 | phone              | 2025-12-01 | 2025-12-31 | December 2025
            rower w zeszłym roku                | rower              | 2025-01-01 | 2025-12-31 | 2025
            bike this year                      | bike               | 2026-01-01 | 2026-12-31 | 2026
            faktura z zeszłego miesiąca         | faktura            | 2026-11-01 | 2026-11-30 | November 2026
            receipts from 2023                  | receipts           | 2023-01-01 | 2023-12-31 | 2023
            gwarancja w 2024 r.                 | gwarancja          | 2024-01-01 | 2024-12-31 | 2024
            """)
    void aTimePhraseBecomesARange(String query, String rest, LocalDate from, LocalDate to, String label) {
        var parsed = TimePhrases.parse(query, TODAY);
        assertThat(parsed.rest()).isEqualTo(rest);
        assertThat(parsed.range()).isEqualTo(new TimePhrases.Range(from, to, label));
    }

    @Test
    void lastSpringInSpringIsTheYearBefore() {
        var parsed = TimePhrases.parse("last spring", LocalDate.of(2026, 4, 10));
        assertThat(parsed.range().from()).isEqualTo(LocalDate.of(2025, 3, 1));
        assertThat(parsed.rest()).isEmpty();
    }

    @Test
    void wordsThatOnlyLookLikeTimeAreLeftAlone() {
        for (var query :
                new String[] {"spring mattress", "2 lata gwarancji", "it may break", "model 3000", "rok 2099"}) {
            var parsed = TimePhrases.parse(query, TODAY);
            assertThat(parsed.range()).as(query).isNull();
            assertThat(parsed.rest()).isEqualTo(query);
        }
    }
}
