package pl.damreboot.ownledger.extraction.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** One format per field for values from the LLM or a member; a value that cannot be read becomes {@code null}. */
final class Values {

    static final int MAX_TEXT = 200;

    private Values() {}

    static @Nullable String text(@Nullable String value) {
        if (value == null) {
            return null;
        }
        var stripped = value.strip().replaceAll("\\s+", " ");
        if (stripped.isEmpty() || stripped.equalsIgnoreCase("null")) {
            return null;
        }
        return stripped.length() > MAX_TEXT ? stripped.substring(0, MAX_TEXT) : stripped;
    }

    static @Nullable String date(@Nullable String value, LocalDate today) {
        var text = text(value);
        if (text == null) {
            return null;
        }
        try {
            var date = LocalDate.parse(text);
            return date.isAfter(today.plusDays(1)) || date.getYear() < 1970 ? null : date.toString();
        } catch (DateTimeParseException notADate) {
            return null;
        }
    }

    static @Nullable String amount(@Nullable String value) {
        var text = text(value);
        if (text == null) {
            return null;
        }
        var digits = text.replaceAll("[^0-9,.\\-]", "");
        if (digits.contains(",") && digits.contains(".")) {
            digits = digits.replace(",", "");
        }
        digits = digits.replace(',', '.');
        try {
            var amount = new BigDecimal(digits).setScale(2, RoundingMode.HALF_UP);
            return amount.abs().compareTo(new BigDecimal("1000000000")) >= 0 ? null : amount.toPlainString();
        } catch (NumberFormatException notANumber) {
            return null;
        }
    }

    static @Nullable String quantity(@Nullable String value) {
        var amount = amount(value);
        return amount == null
                ? null
                : new BigDecimal(amount).stripTrailingZeros().toPlainString();
    }

    static @Nullable String currency(@Nullable String value) {
        var text = text(value);
        if (text == null) {
            return null;
        }
        var code = text.toUpperCase(Locale.ROOT);
        if (code.equals("ZŁ") || code.equals("ZL")) {
            return "PLN";
        }
        return code.matches("[A-Z]{3}") ? code : null;
    }

    /** Without spaces and dashes; a 10-digit Polish NIP must pass its checksum. */
    static @Nullable String taxId(@Nullable String value) {
        var text = text(value);
        if (text == null) {
            return null;
        }
        var id = text.toUpperCase(Locale.ROOT).replaceAll("[\\s\\-.]", "");
        if (id.startsWith("PL") && id.length() == 12) {
            id = id.substring(2);
        }
        if (id.matches("\\d{10}")) {
            return ReceiptRules.nipValid(id) ? id : null;
        }
        return id.matches("[A-Z0-9]{6,20}") ? id : null;
    }

    static @Nullable String months(@Nullable Integer value) {
        return value == null || value <= 0 || value > 600 ? null : value.toString();
    }

    /** Equal for a person: case, accents and spacing aside. */
    static boolean same(@Nullable String a, @Nullable String b) {
        if (a == null || b == null) {
            return a == null && b == null;
        }
        return Text.plain(a)
                .replaceAll("\\s+", " ")
                .strip()
                .equals(Text.plain(b).replaceAll("\\s+", " ").strip());
    }
}
