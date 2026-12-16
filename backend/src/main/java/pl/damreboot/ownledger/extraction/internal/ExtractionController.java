package pl.damreboot.ownledger.extraction.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pl.damreboot.ownledger.spaces.api.Role;
import pl.damreboot.ownledger.spaces.api.SpaceContext;
import pl.damreboot.ownledger.spaces.api.SpaceRole;

@RestController
@Validated
@RequestMapping("/api/spaces/{spaceId}")
@Tag(name = "Extraction", description = "Details read from documents: shop, date, total, lines, warranty")
class ExtractionController {

    private static final String AMOUNT = "-?\\d{1,10}(\\.\\d{1,2})?";
    private static final String QUANTITY = "\\d{1,7}(\\.\\d{1,3})?";

    private final ExtractionService extraction;
    private final ExtractionJob.Starter starter;

    ExtractionController(ExtractionService extraction, ExtractionJob.Starter starter) {
        this.extraction = extraction;
        this.starter = starter;
    }

    record LineInput(
            @NotBlank @Size(max = Values.MAX_TEXT) String name,
            @Nullable @Pattern(regexp = QUANTITY) String quantity,
            @Nullable @Pattern(regexp = AMOUNT) String unitPrice,
            @Nullable @Pattern(regexp = AMOUNT) String amount) {}

    record ConfirmationInput(
            @Nullable @Size(max = Values.MAX_TEXT) String vendor,
            @Nullable @Size(max = 40) String taxId,
            @Nullable @Size(max = 80) String number,

            @Nullable @Pattern(regexp = "\\d{4}-\\d{2}-\\d{2}") String date,

            @Nullable @Pattern(regexp = AMOUNT) String total,
            @Nullable @Pattern(regexp = "[A-Z]{3}") String currency,
            @Nullable @Pattern(regexp = AMOUNT) String vat,
            @Nullable @Min(1) @Max(600) Integer warrantyMonths,
            @Nullable @Size(max = Values.MAX_TEXT) String product,
            @Nullable @Size(max = 80) String serialNumber,
            @NotNull @Size(max = 200) List<@Valid LineInput> lines) {}

    @GetMapping("/documents/{documentId}/extraction")
    @SpaceRole(Role.VIEWER)
    @Operation(
            operationId = "getExtraction",
            summary = "The details read from a document, each with its confidence, source and reason",
            description = "404 `extraction-not-found` while the document is still being read.")
    ExtractionService.ExtractionView get(SpaceContext space, @PathVariable UUID documentId) {
        return extraction.get(space, documentId);
    }

    @PutMapping("/documents/{documentId}/extraction")
    @SpaceRole(Role.EDITOR)
    @Operation(
            operationId = "confirmExtraction",
            summary = "Confirm or correct the details; changed values are kept as examples for the next documents")
    ExtractionService.ExtractionView confirm(
            SpaceContext space, @PathVariable UUID documentId, @Valid @RequestBody ConfirmationInput input) {
        return extraction.confirm(
                space,
                documentId,
                new ExtractionService.Confirmation(
                        input.vendor(),
                        input.taxId(),
                        input.number(),
                        input.date(),
                        input.total(),
                        input.currency(),
                        input.vat(),
                        input.warrantyMonths(),
                        input.product(),
                        input.serialNumber(),
                        input.lines().stream()
                                .map(l -> new ExtractionService.ConfirmedLine(
                                        l.name(), l.quantity(), l.unitPrice(), l.amount()))
                                .toList()));
    }

    @PostMapping("/documents/{documentId}/extraction/read")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @SpaceRole(Role.EDITOR)
    @Operation(
            operationId = "readExtractionAgain",
            summary = "Read the details again in the background; replaces confirmed ones")
    void readAgain(SpaceContext space, @PathVariable UUID documentId) {
        extraction.readAgain(space, documentId, starter);
    }

    @GetMapping("/extractions/to-review")
    @SpaceRole(Role.VIEWER)
    @Operation(operationId = "extractionsToReview", summary = "Documents whose details wait for a member, newest first")
    ExtractionService.ReviewQueue toReview(
            SpaceContext space, @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return extraction.toReview(space, size);
    }
}
