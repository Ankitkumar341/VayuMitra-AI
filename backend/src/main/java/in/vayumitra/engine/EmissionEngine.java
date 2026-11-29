package in.vayumitra.engine;

import in.vayumitra.api.dto.GroundedPlanContext;
import in.vayumitra.api.dto.HouseholdProfileRequest;
import in.vayumitra.config.VayuMitraProperties;
import org.springframework.stereotype.Component;

@Component
public class EmissionEngine {

    private static final int COMMUTE_DAYS_PER_WEEK = 5;

    private final VayuMitraProperties properties;

    public EmissionEngine(VayuMitraProperties properties) {
        this.properties = properties;
    }

    public GroundedPlanContext.EmissionBaseline calculateBaseline(HouseholdProfileRequest profile) {
        double weeklyKm = profile.dailyCommuteKm() * COMMUTE_DAYS_PER_WEEK;
        String commuteKey = profile.commuteMode().name();
        String cookingKey = profile.cookingFuel().name();

        double commuteCo2Factor = properties.engine().commuteCo2KgPerKm().getOrDefault(commuteKey, 0.0);
        double commutePm25Factor = properties.engine().commutePm25GPerKm().getOrDefault(commuteKey, 0.0);
        double cookingCo2 = properties.engine().cookingCo2KgPerWeek().getOrDefault(cookingKey, 0.0);
        double cookingPm25 = properties.engine().cookingPm25GPerWeek().getOrDefault(cookingKey, 0.0);

        double commuteCo2 = roundTwoDecimals(weeklyKm * commuteCo2Factor);
        double commutePm25 = roundTwoDecimals(weeklyKm * commutePm25Factor);

        return new GroundedPlanContext.EmissionBaseline(
                commuteCo2,
                roundTwoDecimals(cookingCo2),
                roundTwoDecimals(commuteCo2 + cookingCo2),
                commutePm25,
                roundTwoDecimals(cookingPm25),
                roundTwoDecimals(commutePm25 + cookingPm25));
    }

    public double commuteCo2Factor(HouseholdProfileRequest.CommuteMode mode) {
        return properties.engine().commuteCo2KgPerKm().getOrDefault(mode.name(), 0.0);
    }

    public double commutePm25Factor(HouseholdProfileRequest.CommuteMode mode) {
        return properties.engine().commutePm25GPerKm().getOrDefault(mode.name(), 0.0);
    }

    public double cookingCo2Weekly(HouseholdProfileRequest.CookingFuel fuel) {
        return properties.engine().cookingCo2KgPerWeek().getOrDefault(fuel.name(), 0.0);
    }

    public double cookingPm25Weekly(HouseholdProfileRequest.CookingFuel fuel) {
        return properties.engine().cookingPm25GPerWeek().getOrDefault(fuel.name(), 0.0);
    }

    private double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
