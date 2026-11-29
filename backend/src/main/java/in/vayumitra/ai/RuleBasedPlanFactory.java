package in.vayumitra.ai;

import in.vayumitra.api.dto.GeneratedPlanResponse;
import in.vayumitra.api.dto.GroundedPlanContext;
import in.vayumitra.api.dto.HouseholdProfileRequest;
import in.vayumitra.engine.SwapCatalog;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class RuleBasedPlanFactory {

    public AiPlanDraft createDraft(
            HouseholdProfileRequest profile,
            GroundedPlanContext context,
            List<SwapCatalog.CatalogEntry> catalog) {
        String bestSlot = context.windows().bestWindow().startTime() + "–" + context.windows().bestWindow().endTime();
        String worstSlot = context.windows().worstWindow().startTime() + "–" + context.windows().worstWindow().endTime();

        List<AiPlanDraft.RoutineDraft> routine = List.of(
                new AiPlanDraft.RoutineDraft(
                        "Morning Inversion",
                        "06:00–09:30",
                        List.of(
                                "Keep bedroom and balcony doors sealed during early-morning inversion.",
                                "Schedule outdoor exercise after " + context.windows().bestWindow().startTime()
                                        + " or switch to indoor stretching.",
                                "Wear a fitted N95 mask if commuting before 09:30."),
                        "Avoids peak morning ground-level PM2.5 trapping.",
                        context.windows().overnightStagnationRisk()
                                ? "Overnight stagnation alert active: delay outdoor walks."
                                : "Moderate morning dispersion; still prefer N95 on busy roads."),
                new AiPlanDraft.RoutineDraft(
                        "Midday",
                        bestSlot,
                        List.of(
                                "Use your Clean-Air Window (" + bestSlot + ") for essential outdoor errands.",
                                context.ventilation().status().equals("KEEP_CLOSED")
                                        ? "Keep windows closed; run exhaust fan only while cooking."
                                        : "Cross-ventilate briefly during this lowest-AQI slot."),
                        "Takes advantage of the lowest 2-hour mean US AQI ("
                                + Math.round(context.windows().bestWindow().meanUsAqi()) + ").",
                        "Check live AQI before prolonged outdoor activity."),
                new AiPlanDraft.RoutineDraft(
                        "Evening Traffic Peak",
                        worstSlot,
                        List.of(
                                "Avoid arterial roads during " + worstSlot + " when traffic and cooling air spike PM2.5.",
                                "Turn on kitchen chimney/exhaust and wet-mop floors instead of dry sweeping."),
                        "Cuts peak commute and indoor resuspension exposure.",
                        "Worst forecast window (mean US AQI ~"
                                + Math.round(context.windows().worstWindow().meanUsAqi()) + ")."),
                new AiPlanDraft.RoutineDraft(
                        "Night",
                        "21:30–06:00",
                        List.of(
                                profile.hasAirPurifier()
                                        ? "Run HEPA purifier on medium/sleep mode in the main bedroom with door closed."
                                        : "Seal window/door gaps with damp cloth or draft stoppers in sleeping rooms.",
                                "Avoid burning incense, mosquito coils, or candles indoors."),
                        "Protects 8 hours of overnight respiratory recovery.",
                        "Indoor sources accumulate rapidly when windows are closed."));

        List<AiPlanDraft.HackDraft> hacks = buildHacks(profile);

        List<AiPlanDraft.SwapSelection> selectedSwaps = catalog.stream()
                .limit(4)
                .map(entry -> new AiPlanDraft.SwapSelection(
                        entry.id(),
                        String.format("Saves %.1f kg CO2 and %.1f g PM2.5 per week while cutting daily exposure.",
                                entry.weeklyCo2SavedKg(), entry.weeklyPm25AvoidedG())))
                .toList();

        List<AiPlanDraft.MemberTipDraft> memberTips = buildMemberTips(profile);

        String enAdvisory = String.format(
                "RWA Air Alert for %s: Live US AQI is %d (%s). Please avoid leaf/waste burning, "
                        + "schedule outdoor maintenance during %s, and keep sensitive groups indoors during %s.",
                context.aqi().city(),
                context.aqi().usAqi(),
                context.aqi().severity().getLabel(),
                bestSlot,
                worstSlot);

        String hiAdvisory = String.format(
                "%s के लिए आरडब्ल्यूए वायु सूचना: वर्तमान यूएस एक्यूआई %d (%s) है। कृपया कचरा या सूखे पत्ते न जलाएं, "
                        + "बाहरी काम %s के स्वच्छ समय में करें और बच्चों व बुजुर्गों को %s के दौरान घर के अंदर रखें।",
                context.aqi().city(),
                context.aqi().usAqi(),
                context.aqi().severity().getLabel(),
                bestSlot,
                worstSlot);

        return new AiPlanDraft(
                routine,
                hacks,
                selectedSwaps,
                memberTips,
                new AiPlanDraft.AdvisoryDraft(enAdvisory, hiAdvisory));
    }

    private List<AiPlanDraft.HackDraft> buildHacks(HouseholdProfileRequest profile) {
        List<AiPlanDraft.HackDraft> hacks = new ArrayList<>();
        hacks.add(new AiPlanDraft.HackDraft(
                "Wet mopping instead of dry broom sweeping",
                "ZERO_COST",
                "Prevents settled PM2.5 and PM10 dust from resuspending into breathing height.",
                0));
        hacks.add(new AiPlanDraft.HackDraft(
                "Eliminate indoor incense, dhoop, and mosquito coils",
                "ZERO_COST",
                "Indoor smouldering smoke can spike room PM2.5 above outdoor smog levels.",
                0));
        hacks.add(new AiPlanDraft.HackDraft(
                "Seal window and balcony door gaps with weather-stripping",
                "LOW_COST",
                "Reduces outdoor PM2.5 infiltration when indoor air is kept still.",
                350));
        hacks.add(new AiPlanDraft.HackDraft(
                "Use fitted N95 / FFP2 masks for outdoor commutes",
                "LOW_COST",
                "Filters >=95% of fine PM2.5 particles during peak traffic exposure.",
                450));
        hacks.add(new AiPlanDraft.HackDraft(
                "DIY Box-Fan + MERV-13 / HEPA filter cube",
                "LOW_COST",
                "Creates an affordable high-CADR scrubber for bedrooms during severe smog episodes.",
                2800));
        if (!profile.hasAirPurifier() || profile.budgetTier() != HouseholdProfileRequest.BudgetTier.LOW) {
            hacks.add(new AiPlanDraft.HackDraft(
                    "True HEPA H13 room air purifier sized to 4.8 ACH",
                    "PREMIUM",
                    "Continuously lowers bedroom PM2.5 by up to 70% with doors closed.",
                    11500));
        }
        return hacks;
    }

    private List<AiPlanDraft.MemberTipDraft> buildMemberTips(HouseholdProfileRequest profile) {
        List<AiPlanDraft.MemberTipDraft> tips = new ArrayList<>();
        for (int i = 0; i < profile.members().size(); i++) {
            HouseholdProfileRequest.MemberInput m = profile.members().get(i);
            String label = "Member " + (i + 1) + " (" + m.type().name() + (m.hasAsthma() ? ", Asthma" : "") + ")";
            String tip;
            if (m.hasAsthma()) {
                tip = "Keep prescribed reliever inhaler accessible, avoid peak traffic hours, and follow your doctor's asthma action plan.";
            } else if (m.type() == HouseholdProfileRequest.MemberType.CHILD) {
                tip = "Move outdoor play to the midday Clean-Air Window and ensure a child-sized mask on high-AQI school commutes.";
            } else if (m.type() == HouseholdProfileRequest.MemberType.ELDERLY) {
                tip = "Shift morning walks to indoors or after midday when inversion clears; stay hydrated.";
            } else {
                tip = "Wear a well-fitted N95 mask on commutes and use the Clean-Air Window for errands.";
            }
            tips.add(new AiPlanDraft.MemberTipDraft(label, tip));
        }
        return tips;
    }
}
