package in.vayumitra.config;

import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "vayumitra")
public record VayuMitraProperties(
        Telemetry telemetry,
        Ai ai,
        RateLimit rateLimit,
        Firebase firebase,
        Engine engine) {

    public record Telemetry(
            String geocodingUrl,
            String airQualityUrl,
            String weatherUrl,
            int timeoutMs,
            int cacheTtlMinutes) {}

    public record Ai(
            ProviderConfig gemini,
            ProviderConfig groq,
            int planCacheTtlMinutes) {

        public record ProviderConfig(
                String apiKey,
                String model,
                String baseUrl,
                int timeoutMs,
                double temperature) {}
    }

    public record RateLimit(int requestsPerMinute) {}

    public record Firebase(
            String webApiKey,
            String projectId,
            String serviceAccountPath,
            String serviceAccountJson) {}

    public record Engine(
            double cigarettePm25Divisor,
            double purifierAchTarget,
            double defaultCeilingHeightM,
            IndoorFactors indoorFactors,
            MemberWeights memberWeights,
            Map<String, Double> commuteCo2KgPerKm,
            Map<String, Double> commutePm25GPerKm,
            Map<String, Double> cookingCo2KgPerWeek,
            Map<String, Double> cookingPm25GPerWeek) {

        public record IndoorFactors(
                double windowsOpen,
                double closedNoPurifier,
                double closedWithPurifier,
                double n95Outdoors) {}

        public record MemberWeights(
                double adult,
                double elderly,
                double child,
                double asthma,
                double extraFlagIncrement) {}
    }
}
