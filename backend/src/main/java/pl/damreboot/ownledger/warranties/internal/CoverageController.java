package pl.damreboot.ownledger.warranties.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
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
import pl.damreboot.ownledger.warranties.api.CoverageKind;

@RestController
@Validated
@RequestMapping("/api/spaces/{spaceId}/coverages")
@Tag(name = "Warranties", description = "Warranties, statutory warranty, insurance, inspections and service dates")
class CoverageController {

    private final CoverageService service;

    CoverageController(CoverageService service) {
        this.service = service;
    }

    record CoverageInput(
            @NotNull CoverageKind kind,
            @NotBlank @Size(max = 200) String title,
            @Nullable UUID itemId,
            @Nullable UUID documentId,
            @NotNull LocalDate startsOn,
            @NotNull LocalDate endsOn,
            @Nullable @Min(1) @Max(120) Integer repeatMonths,
            @Nullable @Size(max = 200) String provider,
            @Nullable @Size(max = 2000) String notes) {}

    @GetMapping
    @SpaceRole(Role.VIEWER)
    @Operation(
            operationId = "listCoverages",
            summary = "The space's warranties and dates, the soonest to end first",
            description = "`from` and `to` keep the periods that overlap those days (a calendar month).")
    CoverageService.CoverageList list(
            SpaceContext space,
            @RequestParam(required = false) @Nullable UUID item,
            @RequestParam(required = false) @Nullable CoverageKind kind,
            @RequestParam(required = false) Periods.@Nullable State state,
            @RequestParam(required = false) @Nullable LocalDate from,
            @RequestParam(required = false) @Nullable LocalDate to) {
        return service.list(space, item, kind, state, from, to);
    }

    @GetMapping("/summary")
    @SpaceRole(Role.VIEWER)
    @Operation(operationId = "coverageSummary", summary = "How many are running and ending soon, and the next to end")
    CoverageService.Summary summary(SpaceContext space) {
        return service.summary(space);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "createCoverage", summary = "Add a warranty or a date")
    CoverageService.CoverageView create(SpaceContext space, @Valid @RequestBody CoverageInput input) {
        return service.create(space, details(input));
    }

    @GetMapping("/{coverageId}")
    @SpaceRole(Role.VIEWER)
    @Operation(operationId = "getCoverage", summary = "A warranty or date")
    CoverageService.CoverageView get(SpaceContext space, @PathVariable UUID coverageId) {
        return service.get(space, coverageId);
    }

    @PutMapping("/{coverageId}")
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "changeCoverage", summary = "Change a warranty or date")
    CoverageService.CoverageView change(
            SpaceContext space, @PathVariable UUID coverageId, @Valid @RequestBody CoverageInput input) {
        return service.change(space, coverageId, details(input));
    }

    @PostMapping("/{coverageId}/done")
    @SpaceRole(Role.EDITOR)
    @Operation(
            operationId = "markCoverageDone",
            summary = "An inspection or service was done: move it to its next period")
    CoverageService.CoverageView done(SpaceContext space, @PathVariable UUID coverageId) {
        return service.done(space, coverageId);
    }

    @DeleteMapping("/{coverageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "deleteCoverage", summary = "Delete a warranty or date")
    void delete(SpaceContext space, @PathVariable UUID coverageId) {
        service.delete(space, coverageId);
    }

    private static Coverage.Details details(CoverageInput input) {
        if (input.endsOn().isBefore(input.startsOn())) {
            throw Problems.invalid("invalid-dates", "The end cannot come before the start.");
        }
        return new Coverage.Details(
                input.kind(),
                input.title().strip(),
                input.itemId(),
                input.documentId(),
                input.startsOn(),
                input.endsOn(),
                input.repeatMonths(),
                blankToNull(input.provider()),
                blankToNull(input.notes()));
    }

    private static @Nullable String blankToNull(@Nullable String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
