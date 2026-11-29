package in.vayumitra.config;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient telemetryRestClient(VayuMitraProperties properties) {
        return createRestClient(properties.telemetry().timeoutMs());
    }

    @Bean
    public RestClient aiRestClient(VayuMitraProperties properties) {
        int timeoutMs = Math.max(
                properties.ai().gemini().timeoutMs(),
                properties.ai().groq().timeoutMs());
        return createRestClient(timeoutMs);
    }

    private RestClient createRestClient(int timeoutMs) {
        int effectiveTimeout = Math.max(1000, timeoutMs);
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(Math.min(effectiveTimeout, 5000)))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(effectiveTimeout));
        return RestClient.builder()
                .requestFactory(factory)
                .build();
    }
}
