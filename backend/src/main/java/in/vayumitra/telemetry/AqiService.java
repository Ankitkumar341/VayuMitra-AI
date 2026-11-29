package in.vayumitra.telemetry;

import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.config.CacheConfig;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
public class AqiService {

    private static final Pattern CITY_PATTERN = Pattern.compile("^[\\p{L}0-9\\s,.'-]{2,80}$");
    private static final Pattern COORDS_LABEL_PATTERN =
            Pattern.compile("^Current Location\\s+(-?\\d+(?:\\.\\d+)?),\\s*(-?\\d+(?:\\.\\d+)?)$");
    private static final String DATA_SOURCE = "Open-Meteo Air Quality & Weather API";
    private static final String DISCLAIMER =
            "Modelled atmospheric data, not a ground sensor. Exposure figures are household estimates, not medical advice.";

    private final OpenMeteoClient openMeteoClient;

    public AqiService(OpenMeteoClient openMeteoClient) {
        this.openMeteoClient = openMeteoClient;
    }

    @Cacheable(cacheNames = CacheConfig.AQI_CACHE, key = "#city.trim().toLowerCase()")
    public AqiSnapshot getCityAqi(String city) {
        String normalized = normalizeAndValidateCity(city);
        Matcher coordsMatcher = COORDS_LABEL_PATTERN.matcher(normalized);
        if (coordsMatcher.matches()) {
            double lat = Double.parseDouble(coordsMatcher.group(1));
            double lon = Double.parseDouble(coordsMatcher.group(2));
            return getAqiByCoords(lat, lon);
        }
        GeocodingResult geo = openMeteoClient.geocodeCity(normalized);
        return buildSnapshot(geo.name(), geo.country(), geo.latitude(), geo.longitude());
    }

    @Cacheable(
            cacheNames = CacheConfig.AQI_CACHE,
            key = "T(java.lang.String).format(T(java.util.Locale).ROOT, 'coords:%.2f,%.2f', #lat, #lon)")
    public AqiSnapshot getAqiByCoords(double lat, double lon) {
        if (!Double.isFinite(lat) || !Double.isFinite(lon) || lat < -90.0 || lat > 90.0 || lon < -180.0 || lon > 180.0) {
            throw new InvalidCityException("Latitude must be between -90 and 90 and longitude between -180 and 180.");
        }
        double roundedLat = Math.round(lat * 100.0) / 100.0;
        double roundedLon = Math.round(lon * 100.0) / 100.0;
        String label = String.format(Locale.ROOT, "Current Location %.2f, %.2f", roundedLat, roundedLon);
        return buildSnapshot(label, "GPS", roundedLat, roundedLon);
    }

    private AqiSnapshot buildSnapshot(String cityName, String country, double lat, double lon) {
        OpenMeteoClient.AirQualityPayload aq = openMeteoClient.fetchAirQuality(lat, lon);
        OpenMeteoClient.WeatherPayload weather = openMeteoClient.fetchWeather(lat, lon);

        OpenMeteoClient.CurrentAirQuality current = aq.current();
        return new AqiSnapshot(
                cityName,
                country,
                lat,
                lon,
                current.usAqi(),
                roundOneDecimal(current.pm25()),
                roundOneDecimal(current.pm10()),
                roundOneDecimal(current.nitrogenDioxide()),
                roundOneDecimal(current.carbonMonoxide()),
                Severity.fromUsAqi(current.usAqi()),
                current.time() != null ? current.time() : "",
                roundOneDecimal(weather.windSpeedKmh()),
                roundOneDecimal(weather.humidityPercent()),
                aq.hourly(),
                DATA_SOURCE,
                DISCLAIMER);
    }

    private String normalizeAndValidateCity(String city) {
        if (city == null || city.trim().isEmpty()) {
            throw new InvalidCityException("City parameter is required.");
        }
        String trimmed = city.trim();
        if (!CITY_PATTERN.matcher(trimmed).matches()) {
            throw new InvalidCityException("City must be 2 to 80 characters without special symbols.");
        }
        return trimmed;
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
