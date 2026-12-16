package pl.damreboot.ownledger.search.internal;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Finds when a search means, in English or Polish, and takes those words out of it: "the drill I bought last spring"
 * becomes "the drill I bought" between 1 March and 31 May of the latest spring that has begun before this one. Pure;
 * the day it is counted from is given. Understands seasons (with "last", "this" or a year), months (with "last" or a
 * year), "last year", "this year", "last month" and a bare year.
 */
final class TimePhrases {

    /** A range of days, both included, with the words that named it and how a person would say it. */
    record Range(LocalDate from, LocalDate to, String label) {}

    /** The query without its time words, and the range they named. */
    record Parsed(String rest, @Nullable Range range) {}

    private enum Season {
        SPRING(Month.MARCH),
        SUMMER(Month.JUNE),
        AUTUMN(Month.SEPTEMBER),
        WINTER(Month.DECEMBER);

        final Month first;

        Season(Month first) {
            this.first = first;
        }

        /** The season that begins in {@code year} (winter runs into the next year). */
        Range of(int year) {
            var from = LocalDate.of(year, first, 1);
            var name = name().toLowerCase(Locale.ROOT);
            return new Range(
                    from,
                    from.plusMonths(3).minusDays(1),
                    this == WINTER ? "winter " + year + "/" + (year + 1) % 100 : name + " " + year);
        }

        /** The year in which the season that holds {@code day} began. */
        static int startYear(Season season, LocalDate day) {
            return season == WINTER && day.getMonthValue() < 3 ? day.getYear() - 1 : day.getYear();
        }

        static Season at(LocalDate day) {
            return switch (day.getMonth()) {
                case MARCH, APRIL, MAY -> SPRING;
                case JUNE, JULY, AUGUST -> SUMMER;
                case SEPTEMBER, OCTOBER, NOVEMBER -> AUTUMN;
                default -> WINTER;
            };
        }
    }

    private static final Map<String, Season> SEASONS = Map.ofEntries(
            Map.entry("spring", Season.SPRING),
            Map.entry("summer", Season.SUMMER),
            Map.entry("autumn", Season.AUTUMN),
            Map.entry("fall", Season.AUTUMN),
            Map.entry("winter", Season.WINTER),
            Map.entry("wiosna", Season.SPRING),
            Map.entry("wiosny", Season.SPRING),
            Map.entry("wiosne", Season.SPRING),
            Map.entry("lato", Season.SUMMER),
            Map.entry("latem", Season.SUMMER),
            Map.entry("jesien", Season.AUTUMN),
            Map.entry("jesienia", Season.AUTUMN),
            Map.entry("jesieni", Season.AUTUMN),
            Map.entry("zima", Season.WINTER),
            Map.entry("zimy", Season.WINTER),
            Map.entry("zime", Season.WINTER));

    private static final Map<String, Month> MONTHS = months();

    private static final String LAST = "(?:last|previous|zeszl\\w*|ubiegl\\w*|ostatni\\w*|poprzedni\\w*)";
    private static final String THIS = "(?:this|tej|ten|tym|biezac\\w*|obecn\\w*)";
    private static final String SEASON = "(" + String.join("|", SEASONS.keySet()) + ")";
    private static final String MONTH = "(" + String.join("|", MONTHS.keySet()) + ")";
    private static final String YEAR = "((?:19|20)\\d{2})";
    private static final String IN = "(?:(?:in|during|w|we|na|of|from|z)\\s+)?";

    private static final Pattern LAST_SEASON = word(IN + LAST + "\\s+" + SEASON);
    private static final Pattern THIS_SEASON = word(IN + THIS + "\\s+" + SEASON);
    private static final Pattern SEASON_YEAR = word(IN + SEASON + "\\s+" + YEAR);
    private static final Pattern MONTH_YEAR = word(IN + MONTH + "\\s+" + YEAR);
    private static final Pattern LAST_MONTH_NAMED = word(IN + LAST + "\\s+" + MONTH);
    private static final Pattern LAST_YEAR = word(IN + LAST + "\\s+(?:year|rok[a-z]*)");
    private static final Pattern THIS_YEAR = word(IN + THIS + "\\s+(?:year|rok[a-z]*)");
    private static final Pattern LAST_MONTH = word(IN + LAST + "\\s+(?:month|miesiac[a-z]*)");
    private static final Pattern BARE_YEAR = word(IN + "(?:roku\\s+)?" + YEAR + "(?:\\s+(?:r\\.?|roku))?");
    private static final String IN_REQUIRED = "(?:in|during|w|we|na)\\s+";
    // "spring" or "may" alone are often other words; a season or month needs "in"/"w", except the Polish forms that
    // already mean "in" ("wiosną", "latem", "jesienią", "zimą")
    private static final Pattern BARE_SEASON = word("(?:" + IN_REQUIRED + SEASON + "|(wiosna|latem|jesienia|zima))");
    private static final Pattern BARE_MONTH = word(IN_REQUIRED + MONTH);

    private TimePhrases() {}

    static Parsed parse(String query, LocalDate today) {
        var plain = plain(query);
        for (var rule : Rule.values()) {
            var matcher = rule.pattern.matcher(plain);
            if (matcher.find()) {
                var range = rule.range(matcher, today);
                if (range.isPresent()) {
                    var rest = (query.substring(0, matcher.start()) + " " + query.substring(matcher.end()))
                            .replaceAll("\\s+", " ")
                            .strip();
                    return new Parsed(rest, range.get());
                }
            }
        }
        return new Parsed(query.strip(), null);
    }

    private enum Rule {
        LAST_SEASON_RULE(LAST_SEASON) {
            @Override
            Optional<Range> range(Matcher m, LocalDate today) {
                var season = seasonNamed(m.group(1));
                var current = Season.at(today);
                var year = Season.startYear(season, today);
                // the latest such season that has ended, or is not the one we are in
                var range = season.of(year);
                if (season == current || range.from().isAfter(today)) {
                    range = season.of(year - 1);
                }
                return Optional.of(range);
            }
        },
        THIS_SEASON_RULE(THIS_SEASON) {
            @Override
            Optional<Range> range(Matcher m, LocalDate today) {
                var season = seasonNamed(m.group(1));
                return Optional.of(season.of(Season.startYear(season, today)));
            }
        },
        SEASON_YEAR_RULE(SEASON_YEAR) {
            @Override
            Optional<Range> range(Matcher m, LocalDate today) {
                return Optional.of(seasonNamed(m.group(1)).of(Integer.parseInt(m.group(2))));
            }
        },
        MONTH_YEAR_RULE(MONTH_YEAR) {
            @Override
            Optional<Range> range(Matcher m, LocalDate today) {
                return Optional.of(month(YearMonth.of(Integer.parseInt(m.group(2)), monthNamed(m.group(1)))));
            }
        },
        LAST_MONTH_NAMED_RULE(LAST_MONTH_NAMED) {
            @Override
            Optional<Range> range(Matcher m, LocalDate today) {
                var month = monthNamed(m.group(1));
                var year = month.getValue() < today.getMonthValue() ? today.getYear() : today.getYear() - 1;
                return Optional.of(month(YearMonth.of(year, month)));
            }
        },
        LAST_YEAR_RULE(LAST_YEAR) {
            @Override
            Optional<Range> range(Matcher m, LocalDate today) {
                return Optional.of(year(today.getYear() - 1));
            }
        },
        THIS_YEAR_RULE(THIS_YEAR) {
            @Override
            Optional<Range> range(Matcher m, LocalDate today) {
                return Optional.of(year(today.getYear()));
            }
        },
        LAST_MONTH_RULE(LAST_MONTH) {
            @Override
            Optional<Range> range(Matcher m, LocalDate today) {
                return Optional.of(month(YearMonth.from(today).minusMonths(1)));
            }
        },
        BARE_YEAR_RULE(BARE_YEAR) {
            @Override
            Optional<Range> range(Matcher m, LocalDate today) {
                var year = Integer.parseInt(m.group(1));
                return year <= today.getYear() ? Optional.of(year(year)) : Optional.empty();
            }
        },
        BARE_SEASON_RULE(BARE_SEASON) {
            @Override
            Optional<Range> range(Matcher m, LocalDate today) {
                // "in spring": the latest spring that has begun
                var season = seasonNamed(m.group(1) != null ? m.group(1) : m.group(2));
                var range = season.of(Season.startYear(season, today));
                return Optional.of(
                        range.from().isAfter(today) ? season.of(range.from().getYear() - 1) : range);
            }
        },
        BARE_MONTH_RULE(BARE_MONTH) {
            @Override
            Optional<Range> range(Matcher m, LocalDate today) {
                // "in March": the latest March that has begun
                var month = monthNamed(m.group(1));
                var year = month.getValue() <= today.getMonthValue() ? today.getYear() : today.getYear() - 1;
                return Optional.of(month(YearMonth.of(year, month)));
            }
        };

        final Pattern pattern;

        Rule(Pattern pattern) {
            this.pattern = pattern;
        }

        abstract Optional<Range> range(Matcher m, LocalDate today);
    }

    private static Season seasonNamed(@Nullable String name) {
        return java.util.Objects.requireNonNull(SEASONS.get(name), "a season the pattern matched");
    }

    private static Month monthNamed(@Nullable String name) {
        return java.util.Objects.requireNonNull(MONTHS.get(name), "a month the pattern matched");
    }

    private static Range month(YearMonth month) {
        return new Range(
                month.atDay(1),
                month.atEndOfMonth(),
                month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear());
    }

    private static Range year(int year) {
        return new Range(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31), String.valueOf(year));
    }

    /**
     * Lower case without accents, one character for one character, so positions in it are positions in the query
     * ({@code ł} becomes {@code l}; letters that decompose keep only their base).
     */
    static String plain(String text) {
        var out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            var lower = Character.toLowerCase(text.charAt(i));
            if (lower == 'ł') {
                out.append('l');
                continue;
            }
            var base = Normalizer.normalize(String.valueOf(lower), Normalizer.Form.NFD);
            out.append(base.isEmpty() ? lower : base.charAt(0));
        }
        return out.toString();
    }

    private static Pattern word(String regex) {
        return Pattern.compile("(?<![\\p{L}\\p{N}])" + regex + "(?![\\p{L}\\p{N}])");
    }

    private static Map<String, Month> months() {
        var names = new java.util.LinkedHashMap<String, Month>();
        String[][] polish = {
            {"styczen", "styczniu", "stycznia"},
            {"luty", "lutym", "lutego"},
            {"marzec", "marcu", "marca"},
            {"kwiecien", "kwietniu", "kwietnia"},
            {"maj", "maju", "maja"},
            {"czerwiec", "czerwcu", "czerwca"},
            {"lipiec", "lipcu", "lipca"},
            {"sierpien", "sierpniu", "sierpnia"},
            {"wrzesien", "wrzesniu", "wrzesnia"},
            {"pazdziernik", "pazdzierniku", "pazdziernika"},
            {"listopad", "listopadzie", "listopada"},
            {"grudzien", "grudniu", "grudnia"}
        };
        for (var month : Month.values()) {
            names.put(month.getDisplayName(TextStyle.FULL, Locale.ENGLISH).toLowerCase(Locale.ROOT), month);
            for (var name : polish[month.getValue() - 1]) {
                names.put(name, month);
            }
        }
        // longest first, so "marcu" is not read as "marc…"
        var sorted = new java.util.LinkedHashMap<String, Month>();
        names.keySet().stream().sorted((a, b) -> b.length() - a.length()).forEach(k -> sorted.put(k, names.get(k)));
        return java.util.Collections.unmodifiableMap(sorted);
    }
}
