package in.vayumitra.ai;

import in.vayumitra.api.dto.GroundedPlanContext;
import in.vayumitra.api.dto.HouseholdProfileRequest;
import in.vayumitra.engine.SwapCatalog;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class PromptBuilder {

    public String systemPrompt() {
        return """
                You are VayuMitra AI, a practical household air-quality planner for Indian cities.
                Rules you MUST obey:
                1. You never calculate numbers; use only the numbers provided in the grounded context.
                2. Choose swaps ONLY from the provided swapIds list (3 to 5 swaps).
                3. dailyRoutine MUST have exactly 4 windows in order:
                   "Morning Inversion", "Midday", "Evening Traffic Peak", "Night".
                4. iaqHacks MUST have 5 to 7 items with tier in ["ZERO_COST", "LOW_COST", "PREMIUM"].
                   If hasAirPurifier is false, list ZERO_COST and LOW_COST hacks first.
                5. Write communityAdvisory.hi in natural Devanagari Hindi.
                6. Practical tone, no alarmism; for any member with asthma, say to follow their doctor's advice.
                7. Return ONLY valid JSON matching this schema:
                   {
                     "dailyRoutine": [{"windowName":"", "timeRange":"", "actions":["",""], "directImpact":"", "riskNote":""}],
                     "iaqHacks": [{"title":"", "tier":"ZERO_COST|LOW_COST|PREMIUM", "whyItWorks":"", "estimatedCostInr":0}],
                     "selectedSwaps": [{"id":"", "impactExplanation":""}],
                     "memberTips": [{"memberLabel":"", "tip":""}],
                     "communityAdvisory": {"en":"", "hi":""}
                   }
                """;
    }

    public String buildUserPrompt(
            HouseholdProfileRequest profile,
            GroundedPlanContext context,
            List<SwapCatalog.CatalogEntry> catalog) {
        String swapList = catalog.stream()
                .map(s -> String.format("- id=%s | title=%s | co2SavedKg=%.2f | pm25AvoidedG=%.2f",
                        s.id(), s.title(), s.weeklyCo2SavedKg(), s.weeklyPm25AvoidedG()))
                .collect(Collectors.joining("\n"));

        String memberSummary = context.exposure().members().stream()
                .map(m -> String.format("Member %d (%s, asthma=%s, weight=%.1f, cigsNow=%.2f, cigsAfter=%.2f)",
                        m.memberIndex(), m.type(), m.hasAsthma(), m.riskWeight(),
                        m.cigarettesPerDayNow(), m.cigarettesPerDayAfterPlan()))
                .collect(Collectors.joining("; "));

        return String.format("""
                City: %s (%s)
                Live US AQI: %d (%s), PM2.5: %.1f ug/m3, PM10: %.1f ug/m3, Wind: %.1f km/h, Humidity: %.0f%%
                Clean-Air Best Window: %s-%s (mean AQI %.1f)
                Worst Pollution Window: %s-%s (mean AQI %.1f)
                Overnight Stagnation Risk: %s (%s)
                Ventilation Advice: %s - %s
                Household: commute=%s (%.1f km/day), cooking=%s, hasAirPurifier=%s, budget=%s, primaryLanguage=%s
                Baseline Weekly Emissions: %.2f kg CO2, %.2f g PM2.5
                Members: %s
                Allowed swapIds (choose 3 to 5):
                %s
                """,
                context.aqi().city(), context.aqi().country(),
                context.aqi().usAqi(), context.aqi().severity().getLabel(),
                context.aqi().pm25(), context.aqi().pm10(),
                context.aqi().windSpeedKmh(), context.aqi().humidityPercent(),
                context.windows().bestWindow().startTime(), context.windows().bestWindow().endTime(),
                context.windows().bestWindow().meanUsAqi(),
                context.windows().worstWindow().startTime(), context.windows().worstWindow().endTime(),
                context.windows().worstWindow().meanUsAqi(),
                context.windows().overnightStagnationRisk(), context.windows().stagnationReason(),
                context.ventilation().status(), context.ventilation().headline(),
                profile.commuteMode(), profile.dailyCommuteKm(),
                profile.cookingFuel(), profile.hasAirPurifier(),
                profile.budgetTier(), profile.language(),
                context.baseline().totalWeeklyCo2Kg(), context.baseline().totalWeeklyPm25G(),
                memberSummary,
                swapList);
    }

    public String summarizeContext(HouseholdProfileRequest profile, GroundedPlanContext context) {
        return String.format(
                "City=%s | AQI=%d (%s) | PM2.5=%.1f | CleanWindow=%s-%s | Baseline=%.1f kg CO2/wk | Members=%d",
                context.aqi().city(),
                context.aqi().usAqi(),
                context.aqi().severity().name(),
                context.aqi().pm25(),
                context.windows().bestWindow().startTime(),
                context.windows().bestWindow().endTime(),
                context.baseline().totalWeeklyCo2Kg(),
                profile.members().size());
    }
}
