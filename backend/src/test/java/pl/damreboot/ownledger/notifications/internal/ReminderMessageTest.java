package pl.damreboot.ownledger.notifications.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.warranties.api.CoverageCalendar;
import pl.damreboot.ownledger.warranties.api.CoverageKind;

class ReminderMessageTest {

    private static CoverageCalendar.Due due(CoverageKind kind, String title, String item, LocalDate endsOn) {
        return new CoverageCalendar.Due(new SpaceId(UUID.randomUUID()), UUID.randomUUID(), kind, title, item, endsOn);
    }

    @Test
    void saysWhatEndsAndInHowManyDaysFromThePersonsOwnDate() {
        var message = ReminderSweep.message(
                due(CoverageKind.WARRANTY, "Laptop Corvo 14", "Laptop Corvo 14", LocalDate.of(2026, 12, 22)),
                LocalDate.of(2026, 12, 15));
        assertThat(message.title()).isEqualTo("Warranty: Laptop Corvo 14 ends in 7 days");
        assertThat(message.body()).isEqualTo("Warranty: Laptop Corvo 14 ends in 7 days, on 22 Dec 2026.");
        assertThat(message.level()).isEqualTo(Apprise.Level.WARNING);
    }

    @Test
    void inspectionsAreDueAndNameTheirItem() {
        var message = ReminderSweep.message(
                due(CoverageKind.INSPECTION, "Technical inspection", "Car", LocalDate.of(2027, 1, 14)),
                LocalDate.of(2026, 12, 15));
        assertThat(message.title()).isEqualTo("Inspection: Technical inspection (Car) is due in 30 days");
        assertThat(message.level()).isEqualTo(Apprise.Level.INFO);
        var today = ReminderSweep.message(
                due(CoverageKind.SERVICE, "Boiler", "Boiler", LocalDate.of(2026, 12, 15)), LocalDate.of(2026, 12, 15));
        assertThat(today.title()).isEqualTo("Service: Boiler is due today");
    }
}
