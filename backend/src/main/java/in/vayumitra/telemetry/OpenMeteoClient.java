package in.vayumitra.telemetry;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.config.CacheConfig;
import in.vayumitra.config.VayuMitraProperties;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class OpenMeteoClient {

    private static final Logger log = LoggerFactory.getLogger(OpenMeteoClient.class);

    private final RestClient restClient;
    private final VayuMitraProperties properties;

    public OpenMeteoClient(
            @Qualifier("telemetryRestClient") RestClient restClient,
            VayuMitraProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    public List<LocationSuggestion> searchLocations(String query) {
        if (query == null || query.trim().length() < 2) {
            return List.of();
        }
        String encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8);
        String url = properties.telemetry().geocodingUrl()
                + "?name=" + encoded + "&count=10&language=en&format=json";
        try {
            GeocodingResponse response = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(GeocodingResponse.class);
            if (response == null || response.results() == null) {
                return List.of();
            }
            List<LocationSuggestion> suggestions = new ArrayList<>();
            for (GeocodingItem item : response.results()) {
                String hierarchy = buildHierarchy(item);
                suggestions.add(new LocationSuggestion(
                        item.name(),
                        hierarchy,
                        item.admin3() != null ? item.admin3() : "",
                        item.admin2() != null ? item.admin2() : "",
                        item.admin1() != null ? item.admin1() : "",
                        item.country() != null ? item.country() : "",
                        item.latitude(),
                        item.longitude()));
            }
            return suggestions;
        } catch (RestClientException ex) {
            log.warn("Location search failed for query={}", query, ex);
            return List.of();
        }
    }

    private String buildHierarchy(GeocodingItem item) {
        List<String> parts = new ArrayList<>();
        if (item.name() != null && !item.name().isBlank()) parts.add(item.name());
        if (item.admin4() != null && !item.admin4().isBlank() && !parts.contains(item.admin4())) parts.add(item.admin4());
        if (item.admin3() != null && !item.admin3().isBlank() && !parts.contains(item.admin3())) parts.add(item.admin3());
        if (item.admin2() != null && !item.admin2().isBlank() && !parts.contains(item.admin2())) parts.add(item.admin2() + " District");
        if (item.admin1() != null && !item.admin1().isBlank() && !parts.contains(item.admin1())) parts.add(item.admin1());
        if (item.country() != null && !item.country().isBlank() && !parts.contains(item.country())) parts.add(item.country());
        return String.join(", ", parts);
    }

    @Cacheable(cacheNames = CacheConfig.GEOCODE_CACHE, key = "#city.toLowerCase()")
    public GeocodingResult geocodeCity(String city) {
        String encoded = URLEncoder.encode(city, StandardCharsets.UTF_8);
        String url = properties.telemetry().geocodingUrl()
                + "?name=" + encoded + "&count=1&language=en&format=json";
        try {
            GeocodingResponse response = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(GeocodingResponse.class);
            if (response == null || response.results() == null || response.results().isEmpty()) {
                throw new CityNotFoundException(city);
            }
            GeocodingItem item = response.results().getFirst();
            return new GeocodingResult(
                    item.name(),
                    item.country() != null ? item.country() : "",
                    item.latitude(),
                    item.longitude(),
                    item.timezone() != null ? item.timezone() : "auto");
        } catch (CityNotFoundException ex) {
            throw ex;
        } catch (RestClientException ex) {
            log.warn("Geocoding API failed for city={}", city, ex);
            throw new UpstreamUnavailableException("Unable to reach Open-Meteo geocoding service.", ex);
        }
    }

    public AirQualityPayload fetchAirQuality(double lat, double lon) {
        String url = properties.telemetry().airQualityUrl()
                + "?latitude=" + lat
                + "&longitude=" + lon
                + "&current=us_aqi,pm2_5,pm10,nitrogen_dioxide,carbon_monoxide"
                + "&hourly=us_aqi,pm2_5"
                + "&forecast_days=2"
                + "&timezone=auto";
        try {
            AirQualityResponse response = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(AirQualityResponse.class);
            if (response == null || response.current() == null) {
                throw new UpstreamUnavailableException("Open-Meteo returned empty air quality data.", null);
            }
            List<AqiSnapshot.HourlyAqiPoint> points = extractHourly(response.hourly());
            return new AirQualityPayload(response.current(), points);
        } catch (UpstreamUnavailableException ex) {
            throw ex;
        } catch (RestClientException ex) {
            log.warn("Air quality API failed for lat={}, lon={}", lat, lon, ex);
            throw new UpstreamUnavailableException("Unable to reach Open-Meteo air quality service.", ex);
        }
    }

    public WeatherPayload fetchWeather(double lat, double lon) {
        String url = properties.telemetry().weatherUrl()
                + "?latitude=" + lat
                + "&longitude=" + lon
                + "&current=wind_speed_10m,relative_humidity_2m"
                + "&timezone=auto";
        try {
            WeatherResponse response = restClient.get()
                    .uri(url)
                    .retrieve()
                    .body(WeatherResponse.class);
            if (response == null || response.current() == null) {
                return new WeatherPayload(0.0, 50.0);
            }
            return new WeatherPayload(
                    response.current().windSpeed10m(),
                    response.current().relativeHumidity2m());
        } catch (RestClientException ex) {
            log.debug("Weather API fallback used for lat={}, lon={}", lat, lon, ex);
            return new WeatherPayload(0.0, 50.0);
        }
    }

    private List<AqiSnapshot.HourlyAqiPoint> extractHourly(HourlyBlock hourly) {
        List<AqiSnapshot.HourlyAqiPoint> result = new ArrayList<>();
        if (hourly == null || hourly.time() == null || hourly.usAqi() == null) {
            return result;
        }
        int limit = Math.min(48, Math.min(hourly.time().size(), hourly.usAqi().size()));
        for (int i = 0; i < limit; i++) {
            Integer aqi = hourly.usAqi().get(i);
            Double pm25 = (hourly.pm25() != null && i < hourly.pm25().size()) ? hourly.pm25().get(i) : null;
            if (aqi != null) {
                result.add(new AqiSnapshot.HourlyAqiPoint(
                        hourly.time().get(i),
                        aqi,
                        pm25 != null ? pm25 : 0.0));
            }
        }
        return result;
    }

    public record AirQualityPayload(CurrentAirQuality current, List<AqiSnapshot.HourlyAqiPoint> hourly) {}

    public record WeatherPayload(double windSpeedKmh, double humidityPercent) {}

    public record LocationSuggestion(
            String name,
            String label,
            String subDistrict,
            String district,
            String state,
            String country,
            double lat,
            double lon) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GeocodingResponse(List<GeocodingItem> results) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GeocodingItem(
            String name,
            String country,
            String admin1,
            String admin2,
            String admin3,
            String admin4,
            double latitude,
            double longitude,
            String timezone) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AirQualityResponse(CurrentAirQuality current, HourlyBlock hourly) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CurrentAirQuality(
            String time,
            @JsonProperty("us_aqi") int usAqi,
            @JsonProperty("pm2_5") double pm25,
            double pm10,
            @JsonProperty("nitrogen_dioxide") double nitrogenDioxide,
            @JsonProperty("carbon_monoxide") double carbonMonoxide) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record HourlyBlock(
            List<String> time,
            @JsonProperty("us_aqi") List<Integer> usAqi,
            @JsonProperty("pm2_5") List<Double> pm25) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record WeatherResponse(CurrentWeather current) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record CurrentWeather(
            @JsonProperty("wind_speed_10m") double windSpeed10m,
            @JsonProperty("relative_humidity_2m") double relativeHumidity2m) {}
}
