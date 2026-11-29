package in.vayumitra.engine;

import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.api.dto.GroundedPlanContext;
import in.vayumitra.api.dto.HouseholdProfileRequest;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class VentilationAdvisor {

    public GroundedPlanContext.VentilationAdvice advise(
            AqiSnapshot aqi, HouseholdProfileRequest profile) {
        boolean rising = isAqiRising(aqi.hourlyForecast());
        boolean hasCombustionCooking = profile.cookingFuel() != HouseholdProfileRequest.CookingFuel.INDUCTION;

        if (aqi.usAqi() < 100 && !rising) {
            return new GroundedPlanContext.VentilationAdvice(
                    "OPEN",
                    "Safe to open windows now",
                    String.format("Outdoor US AQI is %d (%s) and not rising.", aqi.usAqi(), aqi.severity().getLabel()));
        }

        if (aqi.usAqi() < 150 && hasCombustionCooking) {
            return new GroundedPlanContext.VentilationAdvice(
                    "BRIEF_FLUSH",
                    "10-minute cross-ventilation only during cooking",
                    String.format(
                            "Outdoor AQI is %d, so keep windows closed except a brief 10-min flush to clear %s fumes.",
                            aqi.usAqi(), profile.cookingFuel().name()));
        }

        String trendNote = rising ? " and trending upward" : "";
        return new GroundedPlanContext.VentilationAdvice(
                "KEEP_CLOSED",
                "Keep windows closed",
                String.format(
                        "Outdoor US AQI is %d (%s)%s. Seal gaps and ventilate only during your Clean-Air Window.",
                        aqi.usAqi(), aqi.severity().getLabel(), trendNote));
    }

    private boolean isAqiRising(List<AqiSnapshot.HourlyAqiPoint> points) {
        if (points == null || points.size() < 3) {
            return false;
        }
        return points.get(2).usAqi() > points.get(0).usAqi() + 10;
    }
}
