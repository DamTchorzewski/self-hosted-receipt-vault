package pl.damreboot.ownledger.extraction.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** No local LLM is configured: only the rules run. */
class NoAi implements AiReader {

    @Override
    public boolean enabled() {
        return false;
    }

    @Override
    public String model() {
        return "";
    }

    @Override
    public AiReceipt read(String text, byte @Nullable [] page, List<Example> examples) {
        throw new AiUnavailable("No local AI is configured.", null);
    }
}
