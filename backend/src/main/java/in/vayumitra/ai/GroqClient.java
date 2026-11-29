package in.vayumitra.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import in.vayumitra.config.VayuMitraProperties;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class GroqClient {

    private final RestClient restClient;
    private final VayuMitraProperties properties;

    public GroqClient(
            @Qualifier("aiRestClient") RestClient restClient,
            VayuMitraProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    public boolean isConfigured() {
        String key = properties.ai().groq().apiKey();
        return key != null && !key.isBlank();
    }

    public String modelName() {
        return properties.ai().groq().model();
    }

    public String generateJson(String systemPrompt, String userPrompt) {
        VayuMitraProperties.Ai.ProviderConfig cfg = properties.ai().groq();

        Map<String, Object> body = Map.of(
                "model", cfg.model(),
                "temperature", cfg.temperature(),
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)));

        GroqResponse response = restClient.post()
                .uri(cfg.baseUrl())
                .header("Authorization", "Bearer " + cfg.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(GroqResponse.class);

        if (response == null || response.choices() == null || response.choices().isEmpty()) {
            throw new IllegalStateException("Groq returned empty choices");
        }
        Choice first = response.choices().getFirst();
        if (first.message() == null || first.message().content() == null) {
            throw new IllegalStateException("Groq returned empty message content");
        }
        return first.message().content();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GroqResponse(List<Choice> choices) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Choice(Message message) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Message(String content) {}
}
