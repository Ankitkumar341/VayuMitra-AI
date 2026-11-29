package in.vayumitra.api.dto;

import java.util.List;

public record GroundedPlanContext(
        AqiSnapshot aqi,
        EmissionBaseline baseline,
        ExposureSummary exposure,
        CleanAirWindows windows,
        VentilationAdvice ventilation) {

    public record EmissionBaseline(
            double weeklyCommuteCo2Kg,
            double weeklyCookingCo2Kg,
            double totalWeeklyCo2Kg,
            double weeklyCommutePm25G,
            double weeklyCookingPm25G,
            double totalWeeklyPm25G) {}

    public record ExposureSummary(
            String formulaDescription,
            double householdAvgCigarettesNow,
            double householdAvgCigarettesAfterPlan,
            List<MemberExposure> members) {}

    public record MemberExposure(
            int memberIndex,
            String type,
            boolean hasAsthma,
            double riskWeight,
            double cigarettesPerDayNow,
            double cigarettesPerDayAfterPlan) {}

    public record CleanAirWindows(
            WindowSlot bestWindow,
            WindowSlot worstWindow,
            boolean overnightStagnationRisk,
            String stagnationReason) {}

    public record WindowSlot(
            String startTime,
            String endTime,
            double meanUsAqi) {}

    public record VentilationAdvice(
            String status,
            String headline,
            String reason) {}
}
