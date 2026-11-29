package in.vayumitra.route;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.telemetry.AqiService;
import in.vayumitra.telemetry.InvalidCityException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class CleanRouteService {

    private static final String DEFAULT_OSRM_BASE = "https://router.project-osrm.org/route/v1";

    private final AqiService aqiService;
    private final RestClient restClient;
    private final String osrmBaseUrl;

    @Autowired
    public CleanRouteService(
            AqiService aqiService,
            @Qualifier("telemetryRestClient") RestClient restClient) {
        this(aqiService, restClient, DEFAULT_OSRM_BASE);
    }

    CleanRouteService(AqiService aqiService, RestClient restClient, String osrmBaseUrl) {
        this.aqiService = aqiService;
        this.restClient = restClient;
        this.osrmBaseUrl = osrmBaseUrl;
    }

    public CleanRouteDtos.CleanRouteResponse findCleanestRoute(CleanRouteDtos.CleanRouteRequest req) {
        validateCoords(req.fromLat(), req.fromLon());
        validateCoords(req.toLat(), req.toLon());
        String mode = normalizeMode(req.mode());
        String profile = "WALK".equals(mode) ? "foot" : "driving";

        List<OsrmRoute> osrmRoutes = new ArrayList<>(fetchOsrmRoutes(
                profile,
                String.format(Locale.ROOT, "%.5f,%.5f;%.5f,%.5f", req.fromLon(), req.fromLat(), req.toLon(), req.toLat()),
                true));

        if (osrmRoutes.isEmpty()) {
            throw new InvalidCityException("No drivable/walkable route found between these two locations.");
        }

        // Probe perpendicular corridors on both sides whenever fewer than 3 distinct routes exist.
        if (osrmRoutes.size() < 3) {
            double midLat = (req.fromLat() + req.toLat()) / 2.0;
            double midLon = (req.fromLon() + req.toLon()) / 2.0;
            double dLat = req.toLat() - req.fromLat();
            double dLon = req.toLon() - req.fromLon();
            double len = Math.hypot(dLat, dLon);
            if (len > 0.004) {
                double offset = Math.min(0.06, Math.max(0.014, len * 0.28));
                OsrmRoute primary = osrmRoutes.get(0);
                for (double sign : new double[] { 1.0, -1.0 }) {
                    double altLat = midLat + sign * (-dLon / len) * offset;
                    double altLon = midLon + sign * (dLat / len) * offset;
                    try {
                        List<OsrmRoute> detour = fetchOsrmRoutes(
                                profile,
                                String.format(
                                        Locale.ROOT,
                                        "%.5f,%.5f;%.5f,%.5f;%.5f,%.5f",
                                        req.fromLon(),
                                        req.fromLat(),
                                        altLon,
                                        altLat,
                                        req.toLon(),
                                        req.toLat()),
                                false);
                        for (OsrmRoute r : detour) {
                            boolean duplicate = osrmRoutes.stream().anyMatch(existing ->
                                    Math.abs(r.distance() - existing.distance()) < 150.0
                                            && Math.abs(r.duration() - existing.duration()) < 25.0);
                            if (!duplicate && r.duration() <= primary.duration() * 1.85) {
                                osrmRoutes.add(r);
                            }
                        }
                    } catch (RuntimeException ignored) {
                        // Keep existing routes if optional corridor probe fails.
                    }
                }
            }
        }

        AqiSnapshot originAqi = aqiService.getAqiByCoords(req.fromLat(), req.fromLon());
        AqiSnapshot destAqi = aqiService.getAqiByCoords(req.toLat(), req.toLon());
        AqiSnapshot directMidAqi = aqiService.getAqiByCoords(
                (req.fromLat() + req.toLat()) / 2.0,
                (req.fromLon() + req.toLon()) / 2.0);

        double basePm25 = (originAqi.pm25() + directMidAqi.pm25() + destAqi.pm25()) / 3.0;
        double wind = (originAqi.windSpeedKmh() + destAqi.windSpeedKmh()) / 2.0;
        int liveAqi = (int) Math.round((originAqi.usAqi() + destAqi.usAqi()) / 2.0);

        List<CleanRouteDtos.RouteOption> scored = new ArrayList<>();
        for (int i = 0; i < osrmRoutes.size(); i++) {
            OsrmRoute r = osrmRoutes.get(i);
            double routePm25Base = basePm25;
            if (r.geometry() != null && r.geometry().coordinates() != null && !r.geometry().coordinates().isEmpty()) {
                List<List<Double>> coords = r.geometry().coordinates();
                List<Double> midPt = coords.get(coords.size() / 2);
                if (midPt.size() >= 2) {
                    AqiSnapshot corridorMid = aqiService.getAqiByCoords(midPt.get(1), midPt.get(0));
                    routePm25Base = (originAqi.pm25() + corridorMid.pm25() + destAqi.pm25()) / 3.0;
                }
            }
            scored.add(scoreRoute(r, i, mode, routePm25Base, wind));
        }

        CleanRouteDtos.RouteOption fastest = scored.stream()
                .min(Comparator.comparingInt(CleanRouteDtos.RouteOption::durationMin)
                        .thenComparingDouble(CleanRouteDtos.RouteOption::distanceKm))
                .orElseThrow();

        CleanRouteDtos.RouteOption cleanest = scored.stream()
                .min(Comparator.comparingDouble(CleanRouteDtos.RouteOption::estimatedInhaledUg)
                        .thenComparingInt(CleanRouteDtos.RouteOption::durationMin))
                .orElse(fastest);

        int reductionPct = fastest.estimatedInhaledUg() > 0.1
                ? (int) Math.max(0, Math.round(((fastest.estimatedInhaledUg() - cleanest.estimatedInhaledUg())
                        / fastest.estimatedInhaledUg()) * 100.0))
                : 0;
        int timeDelta = Math.max(0, cleanest.durationMin() - fastest.durationMin());

        List<String> insights = buildInsights(mode, fastest, cleanest, reductionPct, timeDelta, wind);

        return new CleanRouteDtos.CleanRouteResponse(
                req.fromLabel().trim(),
                req.fromLat(),
                req.fromLon(),
                req.toLabel().trim(),
                req.toLat(),
                req.toLon(),
                mode,
                liveAqi,
                roundOne(basePm25),
                roundOne(wind),
                fastest,
                cleanest,
                scored,
                reductionPct,
                timeDelta,
                insights);
    }

    private CleanRouteDtos.RouteOption scoreRoute(
            OsrmRoute route,
            int idx,
            String mode,
            double basePm25,
            double windSpeedKmh) {
        double distanceKm = Math.max(0.2, route.distance() / 1000.0);
        int durationMin = Math.max(1, (int) Math.round(route.duration() / 60.0));
        if ("WALK".equals(mode)) {
            durationMin = Math.max(3, (int) Math.round((distanceKm / 4.8) * 60.0));
        } else if ("TWO_WHEELER".equals(mode)) {
            durationMin = Math.max(1, (int) Math.round(durationMin * 0.92));
        }

        double highTrafficDist = 0.0;
        double totalStepDist = 0.0;
        if (route.legs() != null) {
            for (OsrmLeg leg : route.legs()) {
                if (leg.steps() == null) {
                    continue;
                }
                for (OsrmStep step : leg.steps()) {
                    double d = Math.max(0.0, step.distance());
                    totalStepDist += d;
                    double speedKmh = step.duration() > 1.0 ? (d / step.duration()) * 3.6 : 0.0;
                    String name = ((step.name() != null ? step.name() : "") + " " + (step.ref() != null ? step.ref() : ""))
                            .toLowerCase(Locale.ROOT);
                    boolean arterial = (step.ref() != null && !step.ref().isBlank())
                            || speedKmh > 52.0
                            || name.contains("highway")
                            || name.contains("expressway")
                            || name.contains("ring road")
                            || name.contains("bypass")
                            || name.contains("flyover")
                            || name.contains("nh")
                            || name.contains("dnd");
                    if (arterial) {
                        highTrafficDist += d;
                    }
                }
            }
        }

        double trafficShare = totalStepDist > 0.0 ? (highTrafficDist / totalStepDist) : (idx == 0 ? 0.75 : 0.30);
        // Near-road tailpipe PM2.5 plumes on busy highways/arterials are ~1.5x-1.8x higher than calmer inner streets.
        double roadMultiplier = 0.72 + (trafficShare * 0.78);
        double windFactor = windSpeedKmh < 4.0 ? 1.10 : (windSpeedKmh > 10.0 ? 0.88 : 1.0);
        double routePm25 = basePm25 * roadMultiplier * windFactor;

        double minuteVentilationM3 = switch (mode) {
            case "WALK" -> 0.022;
            case "CAR" -> 0.010;
            default -> 0.015;
        };
        double modeProtectionFactor = switch (mode) {
            case "CAR" -> 0.42; // closed cabin filter reduction
            case "TWO_WHEELER" -> 1.12; // direct traffic wake plume
            default -> 1.0;
        };

        double inhaledUg = routePm25 * minuteVentilationM3 * durationMin * modeProtectionFactor;
        int highTrafficPct = (int) Math.round(trafficShare * 100.0);

        List<List<Double>> latLonCoords = new ArrayList<>();
        if (route.geometry() != null && route.geometry().coordinates() != null) {
            for (List<Double> pt : route.geometry().coordinates()) {
                if (pt.size() >= 2) {
                    // GeoJSON is [lon, lat]; Leaflet expects [lat, lon].
                    latLonCoords.add(List.of(pt.get(1), pt.get(0)));
                }
            }
        }

        String note = highTrafficPct >= 50
                ? "Higher exposure due to busy arterial roads"
                : "Lower traffic corridor with calmer air dispersion";

        return new CleanRouteDtos.RouteOption(
                "route-" + idx,
                idx == 0 ? "Primary Corridor" : "Alternative Corridor",
                durationMin,
                roundOne(distanceKm),
                roundOne(routePm25),
                roundOne(inhaledUg),
                highTrafficPct,
                note,
                latLonCoords);
    }

    private List<OsrmRoute> fetchOsrmRoutes(String profile, String coordsParam, boolean alternatives) {
        String url = String.format(
                "%s/%s/%s?alternatives=%s&overview=full&geometries=geojson&steps=true",
                osrmBaseUrl,
                profile,
                coordsParam,
                alternatives ? "true" : "false");
        try {
            OsrmResponse res = restClient.get().uri(url).retrieve().body(OsrmResponse.class);
            if (res == null || res.routes() == null) {
                return List.of();
            }
            return res.routes();
        } catch (RestClientException ex) {
            throw new InvalidCityException("Unable to fetch road routes right now. Please try nearby locations.");
        }
    }

    private List<String> buildInsights(
            String mode,
            CleanRouteDtos.RouteOption fastest,
            CleanRouteDtos.RouteOption cleanest,
            int reductionPct,
            int timeDelta,
            double wind) {
        List<String> list = new ArrayList<>();
        if (reductionPct > 0) {
            list.add(String.format(
                    Locale.ROOT,
                    "Cleanest route cuts estimated PM2.5 inhalation by %d%% (%.1f µg vs %.1f µg).",
                    reductionPct,
                    cleanest.estimatedInhaledUg(),
                    fastest.estimatedInhaledUg()));
        } else {
            list.add("Fastest corridor is already the lowest-exposure route available right now.");
        }
        if (timeDelta > 0) {
            list.add(String.format(
                    Locale.ROOT,
                    "Takes +%d min longer (%d min total) to avoid %d%% arterial traffic.",
                    timeDelta,
                    cleanest.durationMin(),
                    fastest.highTrafficPercent()));
        } else {
            list.add(String.format(
                    Locale.ROOT,
                    "Total travel time is %d min across %.1f km with %.1f km/h surface wind.",
                    cleanest.durationMin(),
                    cleanest.distanceKm(),
                    wind));
        }
        String modeTip = switch (mode) {
            case "WALK" -> "Walking elevates breathing rate; an N95 mask cuts particulate intake further.";
            case "CAR" -> "Keep cabin AC on recirculation mode along busy intersections.";
            default -> "Two-wheeler riders face direct tailpipe plumes; wear a snug N95 under your helmet.";
        };
        list.add(modeTip);
        return list;
    }

    private static void validateCoords(double lat, double lon) {
        if (!Double.isFinite(lat) || !Double.isFinite(lon) || lat < -90 || lat > 90 || lon < -180 || lon > 180) {
            throw new InvalidCityException("Invalid route coordinates.");
        }
    }

    private static String normalizeMode(String mode) {
        String upper = mode == null ? "" : mode.trim().toUpperCase(Locale.ROOT);
        return switch (upper) {
            case "WALK", "TWO_WHEELER", "CAR" -> upper;
            default -> "TWO_WHEELER";
        };
    }

    private static double roundOne(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record OsrmResponse(String code, List<OsrmRoute> routes) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record OsrmRoute(double distance, double duration, OsrmGeometry geometry, List<OsrmLeg> legs) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record OsrmGeometry(List<List<Double>> coordinates) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record OsrmLeg(List<OsrmStep> steps) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record OsrmStep(double distance, double duration, String name, String ref) {}
}
