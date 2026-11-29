package in.vayumitra.api.dto;

import in.vayumitra.telemetry.Severity;
import java.util.List;

public record AqiSnapshot(
        String city,
        String country,
        double lat,
        double lon,
        int usAqi,
        double pm25,
        double pm10,
        double no2,
        double co,
        Severity severity,
        String observedAt,
        double windSpeedKmh,
        double humidityPercent,
        List<HourlyAqiPoint> hourlyForecast,
        String source,
        String disclaimer) {

    public record HourlyAqiPoint(
            String time,
            int usAqi,
            double pm25) {}
}
