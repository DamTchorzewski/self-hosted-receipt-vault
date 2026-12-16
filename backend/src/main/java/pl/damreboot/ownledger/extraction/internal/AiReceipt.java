package pl.damreboot.ownledger.extraction.internal;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** What the local LLM returns (Spring AI structured output); every field may be missing. */
record AiReceipt(
        @JsonPropertyDescription("the seller or shop name as printed, never the buyer") @Nullable String vendor,

        @JsonPropertyDescription("the seller's tax id (NIP) or VAT number without spaces") @Nullable String taxId,

        @JsonPropertyDescription("the invoice or receipt number as printed") @Nullable String number,

        @JsonPropertyDescription("the date of sale or purchase as YYYY-MM-DD") @Nullable String date,

        @JsonPropertyDescription("the total paid, digits with a dot and two decimals, e.g. 707.99") @Nullable String total,

        @JsonPropertyDescription("ISO 4217 code of the currency, e.g. PLN") @Nullable String currency,

        @JsonPropertyDescription("the total tax (VAT, PTU) amount, e.g. 132.39") @Nullable String vat,

        @JsonPropertyDescription("the warranty period in months") @Nullable Integer warrantyMonths,

        @JsonPropertyDescription("the main product bought or covered by the warranty") @Nullable String product,

        @JsonPropertyDescription("the serial number of the product") @Nullable String serialNumber,

        @JsonPropertyDescription("the bought lines, without totals, taxes, payments and discounts") @Nullable List<AiLine> lines) {

    record AiLine(
            String name,

            @JsonPropertyDescription("e.g. 2 or 41.23") @Nullable String quantity,

            @JsonPropertyDescription("price of one, e.g. 14.50") @Nullable String unitPrice,

            @JsonPropertyDescription("price of the line, e.g. 29.00") @Nullable String amount) {}
}
