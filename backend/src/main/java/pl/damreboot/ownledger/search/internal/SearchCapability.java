package pl.damreboot.ownledger.search.internal;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import pl.damreboot.ownledger.system.api.Capability;
import pl.damreboot.ownledger.system.api.CapabilityStatus;
import pl.damreboot.ownledger.system.api.CapabilityStatus.State;

/** Whether documents can be found by meaning, and why not. */
@Component
class SearchCapability implements Capability {

    private final Embedder embedder;
    private final JdbcClient jdbc;

    SearchCapability(Embedder embedder, JdbcClient jdbc) {
        this.embedder = embedder;
        this.jdbc = jdbc;
    }

    @Override
    public CapabilityStatus status() {
        if (embedder.enabled() && failing()) {
            return new CapabilityStatus(
                    "semantic",
                    "Search by meaning",
                    State.PROBLEM,
                    "Documents cannot be embedded: is " + embedder.model() + " downloaded (`ollama pull "
                            + embedder.model() + "`)?");
        }
        return embedder.enabled()
                ? new CapabilityStatus(
                        "semantic",
                        "Search by meaning",
                        State.ON,
                        "Documents are found by what they are about with " + embedder.model() + ".")
                : new CapabilityStatus(
                        "semantic",
                        "Search by meaning",
                        State.OFF,
                        "No local model is set up: search finds the words themselves.");
    }

    /** The latest attempts failed and nothing has been embedded since. */
    private boolean failing() {
        return jdbc.sql("""
                        SELECT coalesce(max(updated_at) FILTER (WHERE error IS NOT NULL), 'epoch')
                            > coalesce(max(updated_at) FILTER (WHERE NOT stale), 'epoch')
                        FROM document_embedding""").query(Boolean.class).single();
    }
}
