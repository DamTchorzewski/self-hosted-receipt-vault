package pl.damreboot.ownledger.search.internal;

import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaEmbeddingOptions;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** {@link Embedder} on Ollama through Spring AI. */
class OllamaEmbedder implements Embedder {

    private final SearchProperties properties;
    private final OllamaEmbeddingModel model;

    OllamaEmbedder(SearchProperties properties) {
        this.properties = properties;
        var requests = new JdkClientHttpRequestFactory();
        requests.setReadTimeout(properties.timeout());
        var api = OllamaApi.builder()
                .baseUrl(properties.ollamaUrl() == null ? "" : properties.ollamaUrl())
                .restClientBuilder(RestClient.builder().requestFactory(requests))
                .build();
        this.model = OllamaEmbeddingModel.builder()
                .ollamaApi(api)
                .options(OllamaEmbeddingOptions.builder()
                        .model(properties.model())
                        .keepAlive("5m")
                        .build())
                .build();
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public String model() {
        return properties.model();
    }

    @Override
    public float[] embed(String text) {
        return model.embed(text);
    }
}
