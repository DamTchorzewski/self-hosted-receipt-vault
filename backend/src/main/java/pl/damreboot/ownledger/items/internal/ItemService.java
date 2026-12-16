package pl.damreboot.ownledger.items.internal;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.damreboot.ownledger.documents.api.DocumentContents;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.spaces.api.SpaceContext;
import pl.damreboot.ownledger.spaces.api.SpaceDirectory;

/** Items and their expenses, with what each has cost and is worth today (ADR 0009). */
@Service
class ItemService {

    private final Items items;
    private final Expenses expenses;
    private final DocumentContents documents;
    private final SpaceDirectory spaces;
    private final Clock clock;

    ItemService(Items items, Expenses expenses, DocumentContents documents, SpaceDirectory spaces, Clock clock) {
        this.items = items;
        this.expenses = expenses;
        this.documents = documents;
        this.spaces = spaces;
        this.clock = clock;
    }

    // --- views ---

    /** A linked document: its id and title. */
    record DocumentLink(UUID id, String title) {}

    /** An item in the list: its purchase, value, cost of owning and the spending of the last twelve months. */
    record ItemSummary(
            UUID id,
            String name,
            ItemCategory category,
            LocalDate purchasedOn,
            BigDecimal price,
            String currency,
            BigDecimal paid,
            BigDecimal value,
            BigDecimal perMonth,
            BigDecimal perYear,
            @Nullable LocalDate disposedOn,
            List<BigDecimal> lastYear) {}

    record ExpenseView(
            UUID id,
            LocalDate spentOn,
            ExpenseCategory category,
            BigDecimal amount,
            String description,
            @Nullable DocumentLink document) {}

    record CategoryShare(ExpenseCategory category, BigDecimal amount) {}

    record ValuePoint(LocalDate on, BigDecimal value) {}

    record MonthSpent(String month, BigDecimal spent) {}

    /** What the item has cost and is worth, as the item page shows it. */
    record Costs(
            BigDecimal purchase,
            BigDecimal upgrades,
            BigDecimal care,
            BigDecimal paid,
            BigDecimal value,
            BigDecimal costOfOwning,
            BigDecimal months,
            BigDecimal perMonth,
            BigDecimal perYear,
            List<CategoryShare> byCategory,
            List<ValuePoint> curve,
            List<MonthSpent> lastYear) {}

    record ItemDetail(
            UUID id,
            String name,
            ItemCategory category,
            LocalDate purchasedOn,
            BigDecimal price,
            String currency,
            @Nullable DocumentLink document,
            @Nullable String serialNumber,
            @Nullable String notes,
            Item.Method depreciation,
            @Nullable Integer lifeMonths,
            @Nullable BigDecimal ratePercent,
            BigDecimal residual,
            @Nullable LocalDate disposedOn,
            @Nullable BigDecimal salePrice,
            Costs costs,
            List<ExpenseView> expenses) {}

    record ItemList(List<ItemSummary> items, int total) {}

    /** What the space's items are worth and cost a year, in the space's currency; others are counted apart. */
    record Totals(String currency, int items, BigDecimal value, BigDecimal perYear, int inOtherCurrencies) {}

    // --- reading ---

    @Transactional(readOnly = true)
    ItemList list(
            SpaceContext space, @Nullable String query, @Nullable ItemCategory category, @Nullable UUID document) {
        var all = items.findBySpaceIdOrderByPurchasedOnDesc(space.spaceId());
        var linked = document == null ? null : linkedTo(space.spaceId(), document);
        var needle = query == null || query.isBlank() ? null : query.strip().toLowerCase(java.util.Locale.ROOT);
        var chosen = all.stream()
                .filter(i -> category == null || i.category() == category)
                .filter(i -> needle == null
                        || i.name().toLowerCase(java.util.Locale.ROOT).contains(needle))
                .filter(i -> linked == null || linked.contains(i.id()))
                .toList();
        var costs = costsOf(space.spaceId(), chosen);
        var today = LocalDate.now(clock);
        var summaries = chosen.stream()
                .map(item -> summary(item, Ownership.of(item.owned(), costs.getOrDefault(item.id(), List.of()), today)))
                .toList();
        return new ItemList(summaries, summaries.size());
    }

    @Transactional(readOnly = true)
    ItemDetail get(SpaceContext space, UUID id) {
        return detail(space.spaceId(), find(space.spaceId(), id));
    }

    /** The details of the items of a space among {@code ids}, in that order; missing ones are left out. */
    @Transactional(readOnly = true)
    List<ItemDetail> details(SpaceId spaceId, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        var found = items.findBySpaceIdAndIdIn(spaceId, ids).stream().collect(Collectors.toMap(Item::id, i -> i));
        return ids.stream()
                .distinct()
                .map(found::get)
                .filter(Objects::nonNull)
                .map(item -> detail(spaceId, item))
                .toList();
    }

    @Transactional(readOnly = true)
    Totals totals(SpaceContext space) {
        var currency = spaces.currency(space.spaceId()).orElse("PLN");
        var owned = items.findBySpaceIdOrderByPurchasedOnDesc(space.spaceId()).stream()
                .filter(i -> i.disposedOn() == null || i.disposedOn().isAfter(LocalDate.now(clock)))
                .toList();
        var same = owned.stream().filter(i -> i.currency().equals(currency)).toList();
        var costs = costsOf(space.spaceId(), same);
        var today = LocalDate.now(clock);
        var value = BigDecimal.ZERO;
        var perYear = BigDecimal.ZERO;
        for (var item : same) {
            var result = Ownership.of(item.owned(), costs.getOrDefault(item.id(), List.of()), today);
            value = value.add(result.value());
            perYear = perYear.add(result.perYear());
        }
        return new Totals(
                currency, same.size(), Ownership.money(value), Ownership.money(perYear), owned.size() - same.size());
    }

    // --- changing ---

    @Transactional
    ItemDetail create(SpaceContext space, Item.Details details) {
        checkDocument(space.spaceId(), details.documentId());
        var item = items.save(new Item(space.spaceId(), details, clock.instant()));
        return detail(space.spaceId(), item);
    }

    @Transactional
    ItemDetail change(SpaceContext space, UUID id, Item.Details details) {
        var item = find(space.spaceId(), id);
        checkDocument(space.spaceId(), details.documentId());
        item.change(details, clock.instant());
        return detail(space.spaceId(), items.save(item));
    }

    @Transactional
    void delete(SpaceContext space, UUID id) {
        items.delete(find(space.spaceId(), id));
    }

    @Transactional
    ItemDetail addExpense(SpaceContext space, UUID itemId, Expense.Details details) {
        var item = find(space.spaceId(), itemId);
        checkDocument(space.spaceId(), details.documentId());
        expenses.save(new Expense(space.spaceId(), item.id(), details, clock.instant()));
        return detail(space.spaceId(), item);
    }

    @Transactional
    ItemDetail changeExpense(SpaceContext space, UUID itemId, UUID expenseId, Expense.Details details) {
        var item = find(space.spaceId(), itemId);
        var expense = expenses.findByIdAndItemIdAndSpaceId(expenseId, itemId, space.spaceId())
                .orElseThrow(Problems::expenseNotFound);
        checkDocument(space.spaceId(), details.documentId());
        expense.change(details);
        expenses.save(expense);
        return detail(space.spaceId(), item);
    }

    @Transactional
    ItemDetail deleteExpense(SpaceContext space, UUID itemId, UUID expenseId) {
        var item = find(space.spaceId(), itemId);
        expenses.delete(expenses.findByIdAndItemIdAndSpaceId(expenseId, itemId, space.spaceId())
                .orElseThrow(Problems::expenseNotFound));
        return detail(space.spaceId(), item);
    }

    // --- helpers ---

    private Item find(SpaceId spaceId, UUID id) {
        return items.findByIdAndSpaceId(id, spaceId).orElseThrow(Problems::itemNotFound);
    }

    private void checkDocument(SpaceId spaceId, @Nullable UUID documentId) {
        if (documentId != null && documents.titles(spaceId, List.of(documentId)).isEmpty()) {
            throw Problems.unknownDocument();
        }
    }

    private java.util.Set<UUID> linkedTo(SpaceId spaceId, UUID document) {
        var ids = new HashSet<UUID>();
        items.findBySpaceIdAndDocumentId(spaceId, document).forEach(i -> ids.add(i.id()));
        expenses.findBySpaceIdAndDocumentId(spaceId, document).forEach(e -> ids.add(e.itemId()));
        return ids;
    }

    private Map<UUID, List<Ownership.Cost>> costsOf(SpaceId spaceId, Collection<Item> chosen) {
        if (chosen.isEmpty()) {
            return Map.of();
        }
        return expenses
                .findBySpaceIdAndItemIdIn(spaceId, chosen.stream().map(Item::id).toList())
                .stream()
                .collect(
                        Collectors.groupingBy(Expense::itemId, Collectors.mapping(Expense::cost, Collectors.toList())));
    }

    private static ItemSummary summary(Item item, Ownership.Result result) {
        var details = item.details();
        return new ItemSummary(
                item.id(),
                details.name(),
                details.category(),
                details.purchasedOn(),
                Ownership.money(details.price()),
                details.currency(),
                result.paid(),
                result.value(),
                result.perMonth(),
                result.perYear(),
                details.disposedOn(),
                result.lastYear().stream().map(Ownership.Month::spent).toList());
    }

    private ItemDetail detail(SpaceId spaceId, Item item) {
        var spent = expenses.findBySpaceIdAndItemIdOrderBySpentOnDesc(spaceId, item.id());
        var result =
                Ownership.of(item.owned(), spent.stream().map(Expense::cost).toList(), LocalDate.now(clock));
        var linked = Stream.concat(Stream.of(item.documentId()), spent.stream().map(Expense::documentId))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        var titles = linked.isEmpty() ? Map.<UUID, String>of() : documents.titles(spaceId, linked);
        var details = item.details();
        var byCategory = new ArrayList<CategoryShare>();
        for (var category : ExpenseCategory.values()) {
            byCategory.add(new CategoryShare(category, result.byCategory().getOrDefault(category, BigDecimal.ZERO)));
        }
        var lastYear = new LinkedHashMap<YearMonth, BigDecimal>();
        result.lastYear().forEach(m -> lastYear.put(m.month(), m.spent()));
        return new ItemDetail(
                item.id(),
                details.name(),
                details.category(),
                details.purchasedOn(),
                Ownership.money(details.price()),
                details.currency(),
                link(details.documentId(), titles),
                details.serialNumber(),
                details.notes(),
                details.depreciation(),
                details.lifeMonths(),
                details.ratePercent(),
                Ownership.money(details.residual()),
                details.disposedOn(),
                details.salePrice() == null ? null : Ownership.money(details.salePrice()),
                new Costs(
                        result.purchase(),
                        result.upgrades(),
                        result.care(),
                        result.paid(),
                        result.value(),
                        result.costOfOwning(),
                        result.months(),
                        result.perMonth(),
                        result.perYear(),
                        byCategory.stream()
                                .sorted(Comparator.comparing(CategoryShare::amount)
                                        .reversed())
                                .toList(),
                        result.curve().stream()
                                .map(p -> new ValuePoint(p.on(), p.value()))
                                .toList(),
                        lastYear.entrySet().stream()
                                .map(e -> new MonthSpent(e.getKey().toString(), e.getValue()))
                                .toList()),
                spent.stream()
                        .map(e -> new ExpenseView(
                                e.id(),
                                e.spentOn(),
                                e.category(),
                                Ownership.money(e.amount()),
                                e.description(),
                                link(e.documentId(), titles)))
                        .toList());
    }

    private static @Nullable DocumentLink link(@Nullable UUID id, Map<UUID, String> titles) {
        if (id == null) {
            return null;
        }
        var title = titles.get(id);
        return title == null ? null : new DocumentLink(id, title);
    }
}
