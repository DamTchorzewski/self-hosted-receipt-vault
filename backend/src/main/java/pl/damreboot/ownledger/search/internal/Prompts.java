package pl.damreboot.ownledger.search.internal;

import java.util.Locale;

/**
 * The words some embedding models expect around a document and a query: EmbeddingGemma's "title: … | text: …" and
 * "task: search result | query: …", nomic-embed-text's "search_document:" and "search_query:"; other models get the
 * text as it is.
 */
final class Prompts {

    private Prompts() {}

    static String document(String model, String title, String body, int maxText) {
        var cut = body.length() > maxText ? body.substring(0, maxText) : body;
        var name = model.toLowerCase(Locale.ROOT);
        if (name.startsWith("embeddinggemma")) {
            return "title: " + title + " | text: " + cut;
        }
        if (name.startsWith("nomic-embed")) {
            return "search_document: " + title + "\n" + cut;
        }
        return title + "\n" + cut;
    }

    static String query(String model, String query) {
        var name = model.toLowerCase(Locale.ROOT);
        if (name.startsWith("embeddinggemma")) {
            return "task: search result | query: " + query;
        }
        if (name.startsWith("nomic-embed")) {
            return "search_query: " + query;
        }
        return query;
    }
}
