package pl.damreboot.ownledger.warranties.internal;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.damreboot.ownledger.documents.api.DocumentContents;
import pl.damreboot.ownledger.items.api.ItemNames;
import pl.damreboot.ownledger.shared.SpaceId;
import pl.damreboot.ownledger.spaces.api.SpaceContext;
import pl.damreboot.ownledger.warranties.api.CoverageKind;

/** Coverage periods of a space and where each stands today (ADR 0010). */
@Service
class CoverageService {

    private final Coverages coverages;
    private final ItemNames items;
    private final DocumentContents documents;
    private final Clock clock;

    CoverageService(Coverages coverages, ItemNames items, DocumentContents documents, Clock clock) {
        this.coverages = coverages;
        this.items = items;
        this.documents = documents;
        this.clock = clock;
    }

    /** A linked item or document: its id and name. */
    record Link(UUID id, String name) {}

    record CoverageView(
            UUID id,
            CoverageKind kind,
            String title,
            @Nullable Link item,
            @Nullable Link document,
            LocalDate startsOn,
            LocalDate endsOn,
            @Nullable Integer repeatMonths,
            @Nullable String provider,
            @Nullable String notes,
            boolean fromReceipt,
            Periods.State state,
            long daysLeft,
            double progress) {}

    record CoverageList(List<CoverageView> coverages, int total) {}

    /**
     * The figures of the overview.
     *
     * @param active running today (ending soon included)
     * @param endingSoon ending within 30 days
     * @param next the next five to end, still running
     */
    record Summary(int active, int endingSoon, List<CoverageView> next) {}

    @Transactional(readOnly = true)
    CoverageList list(
            SpaceContext space,
            @Nullable UUID item,
            @Nullable CoverageKind kind,
            Periods.@Nullable State state,
            @Nullable LocalDate from,
            @Nullable LocalDate to) {
        var all = coverages.findBySpaceIdOrderByEndsOnAsc(space.spaceId());
        var chosen = all.stream()
                .filter(c -> item == null || item.equals(c.itemId()))
                .filter(c -> kind == null || kind == c.kind())
                .filter(c -> from == null || !c.endsOn().isBefore(from))
                .filter(c -> to == null || !c.startsOn().isAfter(to))
                .toList();
        var views = views(space.spaceId(), chosen).stream()
                .filter(v -> state == null || state == v.state())
                .toList();
        return new CoverageList(views, views.size());
    }

    @Transactional(readOnly = true)
    Summary summary(SpaceContext space) {
        var views = views(space.spaceId(), coverages.findBySpaceIdOrderByEndsOnAsc(space.spaceId()));
        var running = views.stream()
                .filter(v -> v.state() == Periods.State.ACTIVE || v.state() == Periods.State.ENDING)
                .toList();
        var soon = (int)
                running.stream().filter(v -> v.state() == Periods.State.ENDING).count();
        return new Summary(running.size(), soon, running.stream().limit(5).toList());
    }

    @Transactional(readOnly = true)
    CoverageView get(SpaceContext space, UUID id) {
        return view(space.spaceId(), find(space.spaceId(), id));
    }

    @Transactional
    CoverageView create(SpaceContext space, Coverage.Details details) {
        check(space.spaceId(), details);
        var coverage = coverages.save(new Coverage(space.spaceId(), details, Coverage.Source.MANUAL, clock.instant()));
        return view(space.spaceId(), coverage);
    }

    @Transactional
    CoverageView change(SpaceContext space, UUID id, Coverage.Details details) {
        var coverage = find(space.spaceId(), id);
        check(space.spaceId(), details);
        coverage.change(details, clock.instant());
        coverage.takeOver();
        return view(space.spaceId(), coverage);
    }

    @Transactional
    CoverageView done(SpaceContext space, UUID id) {
        var coverage = find(space.spaceId(), id);
        if (coverage.repeatMonths() == null) {
            throw Problems.invalid("not-repeating", "Only a date that comes back can be marked done.");
        }
        coverage.done(LocalDate.now(clock), clock.instant());
        return view(space.spaceId(), coverage);
    }

    @Transactional
    void delete(SpaceContext space, UUID id) {
        coverages.delete(find(space.spaceId(), id));
    }

    private Coverage find(SpaceId spaceId, UUID id) {
        return coverages.findByIdAndSpaceId(id, spaceId).orElseThrow(Problems::coverageNotFound);
    }

    private void check(SpaceId spaceId, Coverage.Details details) {
        if (details.itemId() != null
                && items.names(spaceId, List.of(details.itemId())).isEmpty()) {
            throw Problems.unknownItem();
        }
        if (details.documentId() != null
                && documents.titles(spaceId, List.of(details.documentId())).isEmpty()) {
            throw Problems.unknownDocument();
        }
    }

    private CoverageView view(SpaceId spaceId, Coverage coverage) {
        return views(spaceId, List.of(coverage)).getFirst();
    }

    private List<CoverageView> views(SpaceId spaceId, List<Coverage> chosen) {
        var itemNames = items.names(
                spaceId,
                chosen.stream().map(Coverage::itemId).filter(Objects::nonNull).toList());
        var titles = documents.titles(
                spaceId,
                chosen.stream()
                        .map(Coverage::documentId)
                        .filter(Objects::nonNull)
                        .toList());
        var today = LocalDate.now(clock);
        return chosen.stream()
                .map(c -> view(c, itemNames, titles, today))
                .sorted(Comparator.comparing(CoverageView::endsOn).thenComparing(CoverageView::title))
                .toList();
    }

    private static CoverageView view(
            Coverage c, Map<UUID, String> itemNames, Map<UUID, String> titles, LocalDate today) {
        var standing = Periods.on(c.startsOn(), c.endsOn(), today);
        var details = c.details();
        return new CoverageView(
                c.id(),
                c.kind(),
                c.title(),
                link(c.itemId(), itemNames),
                link(c.documentId(), titles),
                c.startsOn(),
                c.endsOn(),
                c.repeatMonths(),
                details.provider(),
                details.notes(),
                c.source() == Coverage.Source.RECEIPT,
                standing.state(),
                standing.daysLeft(),
                standing.progress());
    }

    private static @Nullable Link link(@Nullable UUID id, Map<UUID, String> names) {
        var name = id == null ? null : names.get(id);
        return id == null || name == null ? null : new Link(id, name);
    }
}
