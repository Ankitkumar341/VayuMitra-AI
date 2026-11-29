package in.vayumitra.engine;

import in.vayumitra.api.dto.GeneratedPlanResponse;
import in.vayumitra.api.dto.HouseholdProfileRequest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class SwapCatalog {

    private static final int COMMUTE_DAYS_PER_WEEK = 5;

    private final EmissionEngine emissionEngine;

    public SwapCatalog(EmissionEngine emissionEngine) {
        this.emissionEngine = emissionEngine;
    }

    public List<CatalogEntry> applicableSwaps(HouseholdProfileRequest profile) {
        List<CatalogEntry> candidates = new ArrayList<>();
        double weeklyKm = profile.dailyCommuteKm() * COMMUTE_DAYS_PER_WEEK;

        if (profile.commuteMode() == HouseholdProfileRequest.CommuteMode.PETROL_CAR && weeklyKm > 0) {
            candidates.add(commuteSwap(
                    "CAR_TO_PUBLIC_TRANSIT",
                    "Shift 3 days/week from Petrol Car to Metro or Bus",
                    "PETROL_CAR",
                    "PUBLIC_TRANSIT",
                    weeklyKm * 0.6,
                    HouseholdProfileRequest.CommuteMode.PETROL_CAR,
                    HouseholdProfileRequest.CommuteMode.PUBLIC_TRANSIT,
                    0.35));
            candidates.add(commuteSwap(
                    "CARPOOL_2_DAYS",
                    "Carpool with colleagues 2 days/week",
                    "PETROL_CAR",
                    "CARPOOL",
                    weeklyKm * 0.2,
                    HouseholdProfileRequest.CommuteMode.PETROL_CAR,
                    HouseholdProfileRequest.CommuteMode.PUBLIC_TRANSIT,
                    0.15));
            candidates.add(commuteSwap(
                    "CAR_TO_EV",
                    "Transition daily car trips to an EV cab or EV",
                    "PETROL_CAR",
                    "EV",
                    weeklyKm,
                    HouseholdProfileRequest.CommuteMode.PETROL_CAR,
                    HouseholdProfileRequest.CommuteMode.EV,
                    0.30));
        }

        if (profile.commuteMode() == HouseholdProfileRequest.CommuteMode.TWO_WHEELER && weeklyKm > 0) {
            candidates.add(commuteSwap(
                    "TWO_WHEELER_TO_BUS",
                    "Switch 3 days/week from Two-Wheeler to Metro or AC Bus",
                    "TWO_WHEELER",
                    "PUBLIC_TRANSIT",
                    weeklyKm * 0.6,
                    HouseholdProfileRequest.CommuteMode.TWO_WHEELER,
                    HouseholdProfileRequest.CommuteMode.PUBLIC_TRANSIT,
                    0.40));
            candidates.add(commuteSwap(
                    "TWO_WHEELER_TO_EV",
                    "Upgrade daily two-wheeler commute to an electric scooter",
                    "TWO_WHEELER",
                    "EV",
                    weeklyKm,
                    HouseholdProfileRequest.CommuteMode.TWO_WHEELER,
                    HouseholdProfileRequest.CommuteMode.EV,
                    0.25));
        }

        if (weeklyKm > 0
                && profile.dailyCommuteKm() <= 5.0
                && profile.commuteMode() != HouseholdProfileRequest.CommuteMode.WALK_CYCLE
                && profile.commuteMode() != HouseholdProfileRequest.CommuteMode.WFH) {
            candidates.add(commuteSwap(
                    "SHORT_TRIP_WALK_CYCLE",
                    "Walk or cycle short errands (<3 km) during Clean-Air Windows",
                    profile.commuteMode().name(),
                    "WALK_CYCLE",
                    Math.min(weeklyKm, 15.0),
                    profile.commuteMode(),
                    HouseholdProfileRequest.CommuteMode.WALK_CYCLE,
                    0.20));
        }

        if (weeklyKm > 0 && profile.commuteMode() != HouseholdProfileRequest.CommuteMode.WFH) {
            candidates.add(commuteSwap(
                    "WFH_ONE_DAY",
                    "Adopt 1 Work-From-Home / remote day on peak-AQI days",
                    profile.commuteMode().name(),
                    "WFH",
                    profile.dailyCommuteKm(),
                    profile.commuteMode(),
                    HouseholdProfileRequest.CommuteMode.WFH,
                    0.30));
        }

        if (profile.cookingFuel() == HouseholdProfileRequest.CookingFuel.BIOMASS) {
            candidates.add(cookingSwap(
                    "BIOMASS_TO_INDUCTION",
                    "Replace biomass cooking with electric induction + exhaust",
                    "BIOMASS",
                    "INDUCTION",
                    HouseholdProfileRequest.CookingFuel.BIOMASS,
                    HouseholdProfileRequest.CookingFuel.INDUCTION,
                    1.20));
        } else if (profile.cookingFuel() == HouseholdProfileRequest.CookingFuel.LPG
                || profile.cookingFuel() == HouseholdProfileRequest.CookingFuel.PNG) {
            candidates.add(cookingSwap(
                    "GAS_TO_INDUCTION_HYBRID",
                    "Shift 50% of daily boiling/simmering to electric induction",
                    profile.cookingFuel().name(),
                    "INDUCTION",
                    profile.cookingFuel(),
                    HouseholdProfileRequest.CookingFuel.INDUCTION,
                    0.25));
        }

        candidates.add(new CatalogEntry(
                "NO_WASTE_BURNING",
                "Zero leaf/trash burning pledge with RWA & neighbours",
                "OPEN_BURNING",
                "COMPOST_MUNICODE",
                4.5,
                12.0,
                0.35));

        return candidates;
    }

    public Map<String, CatalogEntry> catalogMap(HouseholdProfileRequest profile) {
        Map<String, CatalogEntry> map = new LinkedHashMap<>();
        for (CatalogEntry entry : applicableSwaps(profile)) {
            map.put(entry.id(), entry);
        }
        return map;
    }

    public GeneratedPlanResponse.SwapItem toSwapItem(CatalogEntry entry, String explanation) {
        return new GeneratedPlanResponse.SwapItem(
                entry.id(),
                entry.title(),
                entry.fromMode(),
                entry.toMode(),
                entry.weeklyCo2SavedKg(),
                entry.weeklyPm25AvoidedG(),
                entry.dailyCigaretteReduction(),
                explanation);
    }

    private CatalogEntry commuteSwap(
            String id,
            String title,
            String fromMode,
            String toMode,
            double affectedWeeklyKm,
            HouseholdProfileRequest.CommuteMode fromEnum,
            HouseholdProfileRequest.CommuteMode toEnum,
            double cigReduction) {
        double co2Diff = Math.max(0.0,
                emissionEngine.commuteCo2Factor(fromEnum) - emissionEngine.commuteCo2Factor(toEnum));
        double pmDiff = Math.max(0.0,
                emissionEngine.commutePm25Factor(fromEnum) - emissionEngine.commutePm25Factor(toEnum));
        return new CatalogEntry(
                id,
                title,
                fromMode,
                toMode,
                roundTwoDecimals(affectedWeeklyKm * co2Diff),
                roundTwoDecimals(affectedWeeklyKm * pmDiff),
                cigReduction);
    }

    private CatalogEntry cookingSwap(
            String id,
            String title,
            String fromMode,
            String toMode,
            HouseholdProfileRequest.CookingFuel fromEnum,
            HouseholdProfileRequest.CookingFuel toEnum,
            double cigReduction) {
        double co2Diff = Math.max(0.0,
                emissionEngine.cookingCo2Weekly(fromEnum) - emissionEngine.cookingCo2Weekly(toEnum));
        double pmDiff = Math.max(0.0,
                emissionEngine.cookingPm25Weekly(fromEnum) - emissionEngine.cookingPm25Weekly(toEnum));
        double scale = id.contains("HYBRID") ? 0.5 : 1.0;
        return new CatalogEntry(
                id,
                title,
                fromMode,
                toMode,
                roundTwoDecimals(co2Diff * scale),
                roundTwoDecimals(pmDiff * scale),
                cigReduction);
    }

    private double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public record CatalogEntry(
            String id,
            String title,
            String fromMode,
            String toMode,
            double weeklyCo2SavedKg,
            double weeklyPm25AvoidedG,
            double dailyCigaretteReduction) {}
}
