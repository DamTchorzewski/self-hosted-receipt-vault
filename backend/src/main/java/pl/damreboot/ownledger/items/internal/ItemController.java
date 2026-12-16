package pl.damreboot.ownledger.items.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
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
import pl.damreboot.ownledger.spaces.api.SpaceDirectory;
import pl.damreboot.ownledger.spaces.api.SpaceRole;

@RestController
@Validated
@RequestMapping("/api/spaces/{spaceId}/items")
@Tag(name = "Items", description = "Things the space owns, what they cost and what they are worth")
class ItemController {

    private final ItemService service;
    private final SpaceDirectory spaces;

    ItemController(ItemService service, SpaceDirectory spaces) {
        this.service = service;
        this.spaces = spaces;
    }

    record ItemInput(
            @NotBlank @Size(max = 200) String name,
            @NotNull ItemCategory category,
            @NotNull LocalDate purchasedOn,

            @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal price,

            @Nullable @Pattern(regexp = "[A-Z]{3}") String currency,
            @Nullable UUID documentId,
            @Nullable @Size(max = 80) String serialNumber,
            @Nullable @Size(max = 2000) String notes,
            @NotNull Item.Method depreciation,
            @Nullable @Min(1) @Max(600) Integer lifeMonths,

            @Nullable @DecimalMin(value = "0", inclusive = false) @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal ratePercent,

            @Nullable @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal residual,

            @Nullable LocalDate disposedOn,

            @Nullable @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal salePrice) {}

    record ExpenseInput(
            @NotNull LocalDate spentOn,
            @NotNull ExpenseCategory category,

            @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal amount,

            @NotBlank @Size(max = 200) String description,
            @Nullable UUID documentId) {}

    @GetMapping
    @SpaceRole(Role.VIEWER)
    @Operation(
            operationId = "listItems",
            summary = "The space's items, newest purchase first, with value and cost of owning",
            description = "`document` lists the items a document is linked to, as their purchase or an expense.")
    ItemService.ItemList list(
            SpaceContext space,
            @RequestParam(required = false) @Nullable @Size(max = 200) String q,
            @RequestParam(required = false) @Nullable ItemCategory category,
            @RequestParam(required = false) @Nullable UUID document) {
        return service.list(space, q, category, document);
    }

    @GetMapping("/totals")
    @SpaceRole(Role.VIEWER)
    @Operation(
            operationId = "itemTotals",
            summary = "What the items still owned are worth and cost a year, in the space's currency")
    ItemService.Totals totals(SpaceContext space) {
        return service.totals(space);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "createItem", summary = "Add an item; the currency defaults to the space's")
    ItemService.ItemDetail create(SpaceContext space, @Valid @RequestBody ItemInput input) {
        return service.create(space, details(space, input));
    }

    @GetMapping("/{itemId}")
    @SpaceRole(Role.VIEWER)
    @Operation(operationId = "getItem", summary = "An item with its expenses, costs, value over time and documents")
    ItemService.ItemDetail get(SpaceContext space, @PathVariable UUID itemId) {
        return service.get(space, itemId);
    }

    @PutMapping("/{itemId}")
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "changeItem", summary = "Change an item")
    ItemService.ItemDetail change(SpaceContext space, @PathVariable UUID itemId, @Valid @RequestBody ItemInput input) {
        return service.change(space, itemId, details(space, input));
    }

    @DeleteMapping("/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "deleteItem", summary = "Delete an item and its expenses; linked documents stay")
    void delete(SpaceContext space, @PathVariable UUID itemId) {
        service.delete(space, itemId);
    }

    @PostMapping("/{itemId}/expenses")
    @ResponseStatus(HttpStatus.CREATED)
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "addExpense", summary = "Add an expense to an item, in the item's currency")
    ItemService.ItemDetail addExpense(
            SpaceContext space, @PathVariable UUID itemId, @Valid @RequestBody ExpenseInput input) {
        return service.addExpense(space, itemId, details(input));
    }

    @PutMapping("/{itemId}/expenses/{expenseId}")
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "changeExpense", summary = "Change an expense of an item")
    ItemService.ItemDetail changeExpense(
            SpaceContext space,
            @PathVariable UUID itemId,
            @PathVariable UUID expenseId,
            @Valid @RequestBody ExpenseInput input) {
        return service.changeExpense(space, itemId, expenseId, details(input));
    }

    @DeleteMapping("/{itemId}/expenses/{expenseId}")
    @SpaceRole(Role.EDITOR)
    @Operation(operationId = "deleteExpense", summary = "Delete an expense of an item")
    ItemService.ItemDetail deleteExpense(SpaceContext space, @PathVariable UUID itemId, @PathVariable UUID expenseId) {
        return service.deleteExpense(space, itemId, expenseId);
    }

    private Item.Details details(SpaceContext space, ItemInput input) {
        var method = input.depreciation();
        if (method == Item.Method.STRAIGHT_LINE && input.lifeMonths() == null) {
            throw Problems.invalid("invalid-depreciation", "Straight-line depreciation needs the months of use.");
        }
        if (method == Item.Method.DECLINING_BALANCE && input.ratePercent() == null) {
            throw Problems.invalid("invalid-depreciation", "Declining balance needs the share lost each year.");
        }
        if (input.disposedOn() != null && input.disposedOn().isBefore(input.purchasedOn())) {
            throw Problems.invalid("invalid-dates", "An item cannot be sold or thrown away before it was bought.");
        }
        if (input.salePrice() != null && input.disposedOn() == null) {
            throw Problems.invalid("invalid-dates", "A sale price needs the date the item was sold.");
        }
        var currency = input.currency() != null
                ? input.currency()
                : spaces.currency(space.spaceId()).orElse("PLN");
        return new Item.Details(
                input.name().strip(),
                input.category(),
                input.purchasedOn(),
                input.price(),
                currency,
                input.documentId(),
                blankToNull(input.serialNumber()),
                blankToNull(input.notes()),
                method,
                method == Item.Method.STRAIGHT_LINE ? input.lifeMonths() : null,
                method == Item.Method.DECLINING_BALANCE ? input.ratePercent() : null,
                method == Item.Method.NONE || input.residual() == null ? BigDecimal.ZERO : input.residual(),
                input.disposedOn(),
                input.salePrice());
    }

    private static Expense.Details details(ExpenseInput input) {
        return new Expense.Details(
                input.spentOn(),
                input.category(),
                input.amount(),
                input.description().strip(),
                input.documentId());
    }

    private static @Nullable String blankToNull(@Nullable String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
