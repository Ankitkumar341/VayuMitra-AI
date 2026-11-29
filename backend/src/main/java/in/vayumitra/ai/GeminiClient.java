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
public class GeminiClient {

    private final RestClient restClient;
    private final VayuMitraProperties properties;

    public GeminiClient(
            @Qualifier("aiRestClient") RestClient restClient,
            VayuMitraProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    public boolean isConfigured() {
        String key = properties.ai().gemini().apiKey();
        return key != null && !key.isBlank();
    }

    public String modelName() {
        return properties.ai().gemini().model();
    }

    public String generateJson(String systemPrompt, String userPrompt) {
        VayuMitraProperties.Ai.ProviderConfig cfg = properties.ai().gemini();
        String url = cfg.baseUrl() + "/" + cfg.model() + ":generateContent?key=" + cfg.apiKey();

        Map<String, Object> body = Map.of(
                "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", userPrompt)))),
                "generationConfig", Map.of(
                        "temperature", cfg.temperature(),
                        "responseMimeType", "application/json"));

        GeminiResponse response = restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(GeminiResponse.class);

        if (response == null || response.candidates() == null || response.candidates().isEmpty()) {
            throw new IllegalStateException("Gemini returned empty candidates");
        }
        Candidate first = response.candidates().getFirst();
        if (first.content() == null || first.content().parts() == null || first.content().parts().isEmpty()) {
            throw new IllegalStateException("Gemini returned empty content parts");
        }
        return first.content().parts().getFirst().text();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GeminiResponse(List<Candidate> candidates) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Candidate(Content content) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Content(List<Part> parts) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Part(String text) {}
}
