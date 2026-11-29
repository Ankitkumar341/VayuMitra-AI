package in.vayumitra.engine;

import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.api.dto.GroundedPlanContext;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class CleanAirWindowFinder {

    public GroundedPlanContext.CleanAirWindows analyze(AqiSnapshot aqi) {
        List<AqiSnapshot.HourlyAqiPoint> points = aqi.hourlyForecast();
        if (points == null || points.size() < 2) {
            GroundedPlanContext.WindowSlot fallback = new GroundedPlanContext.WindowSlot(
                    "13:00", "15:00", aqi.usAqi());
            return new GroundedPlanContext.CleanAirWindows(
                    fallback, fallback, isStagnant(aqi), stagnationReason(aqi));
        }

        GroundedPlanContext.WindowSlot best = null;
        GroundedPlanContext.WindowSlot worst = null;

        for (int i = 0; i < points.size() - 1; i++) {
            AqiSnapshot.HourlyAqiPoint first = points.get(i);
            AqiSnapshot.HourlyAqiPoint second = points.get(i + 1);
            double mean = Math.round(((first.usAqi() + second.usAqi()) / 2.0) * 10.0) / 10.0;

            int hour = extractHour(first.time());
            boolean daytime = hour >= 6 && hour <= 20;

            if (daytime && (best == null || mean < best.meanUsAqi())) {
                best = new GroundedPlanContext.WindowSlot(
                        formatSlotTime(first.time()),
                        formatSlotTime(second.time(), true),
                        mean);
            }
            if (worst == null || mean > worst.meanUsAqi()) {
                worst = new GroundedPlanContext.WindowSlot(
                        formatSlotTime(first.time()),
                        formatSlotTime(second.time(), true),
                        mean);
            }
        }

        if (best == null) {
            best = new GroundedPlanContext.WindowSlot(
                    formatSlotTime(points.get(0).time()),
                    formatSlotTime(points.get(1).time(), true),
                    points.get(0).usAqi());
        }
        if (worst == null) {
            worst = best;
        }

        return new GroundedPlanContext.CleanAirWindows(
                best,
                worst,
                isStagnant(aqi),
                stagnationReason(aqi));
    }

    private boolean isStagnant(AqiSnapshot aqi) {
        return aqi.windSpeedKmh() < 5.0 && aqi.humidityPercent() > 70.0;
    }

    private String stagnationReason(AqiSnapshot aqi) {
        if (isStagnant(aqi)) {
            return String.format(
                    "Low wind (%.1f km/h) and high humidity (%.0f%%) trap pollutants near ground level overnight.",
                    aqi.windSpeedKmh(), aqi.humidityPercent());
        }
        return String.format(
                "Current wind (%.1f km/h) and humidity (%.0f%%) allow moderate dispersion.",
                aqi.windSpeedKmh(), aqi.humidityPercent());
    }

    private int extractHour(String isoTime) {
        try {
            return LocalDateTime.parse(isoTime).getHour();
        } catch (DateTimeParseException ex) {
            return 12;
        }
    }

    private String formatSlotTime(String isoTime) {
        return formatSlotTime(isoTime, false);
    }

    private String formatSlotTime(String isoTime, boolean addOneHour) {
        try {
            LocalDateTime dt = LocalDateTime.parse(isoTime);
            if (addOneHour) {
                dt = dt.plusHours(1);
            }
            return String.format("%02d:00", dt.getHour());
        } catch (DateTimeParseException ex) {
            return isoTime;
        }
    }
}
