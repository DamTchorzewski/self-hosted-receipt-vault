package pl.damreboot.ownledger.extraction.internal;

import java.time.Duration;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaChatOptions;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.client.RestClient;

/** {@link AiReader} on Ollama through Spring AI, with the answer bound to {@link AiReceipt} by a JSON schema. */
class OllamaReader implements AiReader {

    static final String SYSTEM = """
            You read receipts, invoices and warranty cards, in Polish or in English, and return their details.
            Use only what the document says. Leave a field null when it is not printed; never guess.
            The seller is the shop or company that sold, never the buyer ("Nabywca", "Bill to").
            Totals, taxes and payments are not lines. OCR may have misread letters and digits (O for 0, l for 1):
            read them as the document meant.""";

    private final AiProperties properties;
    private final ChatClient chat;
    private final BeanOutputConverter<AiReceipt> output = new BeanOutputConverter<>(AiReceipt.class);

    OllamaReader(AiProperties properties) {
        this.properties = properties;
        var requests = new JdkClientHttpRequestFactory();
        requests.setReadTimeout(properties.timeout());
        var api = OllamaApi.builder()
                .baseUrl(properties.url() == null ? "" : properties.url())
                .restClientBuilder(RestClient.builder().requestFactory(requests))
                .build();
        var options = OllamaChatOptions.builder()
                .model(properties.model())
                .temperature(0.0)
                .disableThinking()
                .format(output.getJsonSchemaMap())
                .keepAlive(Duration.ofMinutes(5).toMinutes() + "m")
                .build();
        // No retries here: the job retries with back-off, and a stopped Ollama must not hold a document for minutes.
        this.chat = ChatClient.create(OllamaChatModel.builder()
                .ollamaApi(api)
                .options(options)
                .retryTemplate(new RetryTemplate(RetryPolicy.withMaxRetries(0)))
                .build());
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
    public AiReceipt read(String text, byte @Nullable [] page, List<Example> examples) {
        var prompt = new StringBuilder();
        if (!examples.isEmpty()) {
            prompt.append("Corrections this household made before; follow them for the same shop or wording:\n");
            for (var example : examples) {
                prompt.append("- ").append(example.field()).append(": ");
                if (example.found() != null) {
                    prompt.append('"').append(example.found()).append("\" is ");
                }
                prompt.append('"').append(example.corrected()).append("\"\n");
            }
            prompt.append('\n');
        }
        var cut = text.length() > properties.maxText() ? text.substring(0, properties.maxText()) : text;
        prompt.append("The text of the document:\n\"\"\"\n").append(cut).append("\n\"\"\"");
        try {
            var request = chat.prompt().system(SYSTEM);
            var withUser = page == null
                    ? request.user(prompt.toString())
                    : request.user(user -> user.text(prompt.toString())
                            .media(Media.builder()
                                    .mimeType(MimeTypeUtils.IMAGE_JPEG)
                                    .data(new ByteArrayResource(page))
                                    .build()));
            var receipt = withUser.call().entity(output);
            if (receipt == null) {
                throw new AiUnavailable("The local AI gave no answer.", null);
            }
            return receipt;
        } catch (AiUnavailable e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AiUnavailable("The local AI did not answer: " + e.getMessage(), e);
        }
    }
}
