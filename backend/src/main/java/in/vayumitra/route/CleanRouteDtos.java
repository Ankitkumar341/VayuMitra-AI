package in.vayumitra.route;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public final class CleanRouteDtos {
    private CleanRouteDtos() {}

    public record CleanRouteRequest(
            double fromLat,
            double fromLon,
            @NotBlank String fromLabel,
            double toLat,
            double toLon,
            @NotBlank String toLabel,
            @NotBlank String mode) {}

    public record RouteOption(
            String id,
            String label,
            int durationMin,
            double distanceKm,
            double avgPm25,
            double estimatedInhaledUg,
            int highTrafficPercent,
            String exposureNote,
            List<List<Double>> coordinates) {}

    public record CleanRouteResponse(
            String fromLabel,
            double fromLat,
            double fromLon,
            String toLabel,
            double toLat,
            double toLon,
            String mode,
            int liveAqi,
            double livePm25,
            double windSpeedKmh,
            RouteOption fastestRoute,
            RouteOption cleanestRoute,
            List<RouteOption> allRoutes,
            int reductionPercent,
            int timeDeltaMin,
            List<String> keyInsights) {}
}
