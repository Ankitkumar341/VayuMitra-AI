package in.vayumitra.api.dto;

import java.util.List;

public record GeneratedPlanResponse(
        AqiSnapshot aqiSnapshot,
        GroundedPlanContext.ExposureSummary exposure,
        GroundedPlanContext.CleanAirWindows cleanAirWindows,
        GroundedPlanContext.VentilationAdvice ventilation,
        List<RoutineWindow> dailyRoutine,
        List<IaqHack> iaqHacks,
        List<SwapItem> swaps,
        List<MemberTip> memberTips,
        CommunityAdvisory communityAdvisory,
        ImpactTotals impactTotals,
        PipelineMeta pipelineMeta) {

    public record RoutineWindow(
            String windowName,
            String timeRange,
            List<String> actions,
            String directImpact,
            String riskNote) {}

    public record IaqHack(
            String title,
            String tier,
            String whyItWorks,
            int estimatedCostInr) {}

    public record SwapItem(
            String id,
            String title,
            String fromMode,
            String toMode,
            double weeklyCo2SavedKg,
            double weeklyPm25AvoidedG,
            double dailyCigaretteReduction,
            String impactExplanation) {}

    public record MemberTip(
            String memberLabel,
            String tip) {}

    public record CommunityAdvisory(
            String en,
            String hi) {}

    public record ImpactTotals(
            double maxWeeklyCo2SavedKg,
            double maxWeeklyPm25AvoidedG,
            double maxDailyCigaretteReduction) {}

    public record PipelineMeta(
            String modelUsed,
            String tier,
            long latencyMs,
            String groundedContextSummary,
            List<String> formulas) {}
}
