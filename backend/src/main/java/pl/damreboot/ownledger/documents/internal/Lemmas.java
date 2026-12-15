package pl.damreboot.ownledger.documents.internal;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import morfologik.stemming.polish.PolishStemmer;
import org.jspecify.annotations.Nullable;

/**
 * The dictionary forms of Polish words, from Morfologik's Polish dictionary (the one LanguageTool and Lucene use):
 * "piłę", "pile" and "piły" all give "piła". Documents keep the lemmas of their title, tags and text next to the words
 * themselves, and a search word matches its lemmas as well as its prefix, so any form finds any other.
 */
final class Lemmas {

    /** Shorter words are mostly abbreviations ("b" would become "bardzo", "były", ...), so they keep their form. */
    static final int MIN_LETTERS = 3;

    private static final Pattern WORD = Pattern.compile("\\p{L}{" + MIN_LETTERS + ",}");

    /** Words looked up per document; a long contract is still covered, a runaway text layer is not. */
    private static final int MAX_WORDS = 50_000;

    /** The lookup keeps buffers between calls, so each thread has its own; the dictionary is shared. */
    private static final ThreadLocal<PolishStemmer> STEMMER = ThreadLocal.withInitial(PolishStemmer::new);

    private Lemmas() {}

    /**
     * The lemmas of every word in the texts that differ from the word, each once, space-separated; null when there are
     * none. Words that are their own lemma are indexed already and are left out to keep the column small.
     */
    static @Nullable String of(@Nullable String... texts) {
        var seen = new LinkedHashSet<String>();
        var lemmas = new LinkedHashSet<String>();
        for (var text : texts) {
            if (text == null) {
                continue;
            }
            var matcher = WORD.matcher(text.toLowerCase(Locale.ROOT));
            while (matcher.find() && seen.size() < MAX_WORDS) {
                var word = matcher.group();
                if (seen.add(word)) {
                    for (var lemma : forWord(word)) {
                        if (!lemma.equals(word)) {
                            lemmas.add(lemma);
                        }
                    }
                }
            }
        }
        return lemmas.isEmpty() ? null : String.join(" ", lemmas);
    }

    /** The lemmas of one lower-case word, an empty list when the dictionary does not know it. */
    static List<String> forWord(String word) {
        Set<String> found = new LinkedHashSet<>();
        for (var data : STEMMER.get().lookup(word)) {
            var stem = data.getStem();
            if (stem != null) {
                found.add(stem.toString().toLowerCase(Locale.ROOT));
            }
        }
        return List.copyOf(found);
    }
}
