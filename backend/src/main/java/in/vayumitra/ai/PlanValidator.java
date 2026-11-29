package in.vayumitra.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import in.vayumitra.api.dto.GeneratedPlanResponse;
import in.vayumitra.api.dto.GroundedPlanContext;
import in.vayumitra.api.dto.HouseholdProfileRequest;
import in.vayumitra.engine.SwapCatalog;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class PlanValidator {

    private static final List<String> REQUIRED_WINDOWS = List.of(
            "Morning Inversion", "Midday", "Evening Traffic Peak", "Night");
    private static final Set<String> ALLOWED_TIERS = Set.of("ZERO_COST", "LOW_COST", "PREMIUM");

    private final ObjectMapper objectMapper;
    private final SwapCatalog swapCatalog;

    public PlanValidator(ObjectMapper objectMapper, SwapCatalog swapCatalog) {
        this.objectMapper = objectMapper;
        this.swapCatalog = swapCatalog;
    }

    public AiPlanDraft parseAndValidate(String rawJson) {
        String cleaned = stripCodeFences(rawJson);
        AiPlanDraft draft;
        try {
            draft = objectMapper.readValue(cleaned, AiPlanDraft.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Malformed AI JSON response", ex);
        }

        if (draft == null
                || draft.dailyRoutine() == null || draft.dailyRoutine().size() != 4
                || draft.iaqHacks() == null || draft.iaqHacks().size() < 5
                || draft.selectedSwaps() == null || draft.selectedSwaps().isEmpty()
                || draft.communityAdvisory() == null
                || isBlank(draft.communityAdvisory().en())
                || isBlank(draft.communityAdvisory().hi())) {
            throw new IllegalArgumentException("AI JSON missing required sections or counts");
        }
        return draft;
    }

    public ValidatedSections materializeWithEngineNumbers(
            AiPlanDraft draft,
            HouseholdProfileRequest profile,
            GroundedPlanContext context) {
        List<GeneratedPlanResponse.RoutineWindow> routine = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            AiPlanDraft.RoutineDraft r = draft.dailyRoutine().get(i);
            String windowName = REQUIRED_WINDOWS.get(i);
            List<String> actions = (r.actions() != null && !r.actions().isEmpty())
                    ? r.actions().stream().limit(4).map(a -> cap(a, 180)).toList()
                    : List.of("Follow Clean-Air Window guidance.");
            routine.add(new GeneratedPlanResponse.RoutineWindow(
                    windowName,
                    cap(defaultIfBlank(r.timeRange(), "All day"), 32),
                    actions,
                    cap(defaultIfBlank(r.directImpact(), "Reduces peak PM2.5 exposure."), 160),
                    cap(defaultIfBlank(r.riskNote(), "Monitor live AQI updates."), 160)));
        }

        List<GeneratedPlanResponse.IaqHack> hacks = draft.iaqHacks().stream()
                .limit(7)
                .map(h -> {
                    String tier = (h.tier() != null && ALLOWED_TIERS.contains(h.tier().toUpperCase()))
                            ? h.tier().toUpperCase()
                            : "LOW_COST";
                    int cost = Math.max(0, Math.min(h.estimatedCostInr(), 100_000));
                    return new GeneratedPlanResponse.IaqHack(
                            cap(defaultIfBlank(h.title(), "Indoor air hygiene step"), 90),
                            tier,
                            cap(defaultIfBlank(h.whyItWorks(), "Reduces indoor fine particulate buildup."), 200),
                            cost);
                })
                .toList();

        // Overwrite all swap numeric fields with deterministic SwapCatalog values.
        Map<String, SwapCatalog.CatalogEntry> catalog = swapCatalog.catalogMap(profile);
        Set<String> seenIds = new LinkedHashSet<>();
        List<GeneratedPlanResponse.SwapItem> swaps = new ArrayList<>();
        for (AiPlanDraft.SwapSelection sel : draft.selectedSwaps()) {
            if (sel.id() != null && catalog.containsKey(sel.id()) && seenIds.add(sel.id())) {
                SwapCatalog.CatalogEntry entry = catalog.get(sel.id());
                swaps.add(swapCatalog.toSwapItem(
                        entry,
                        cap(defaultIfBlank(sel.impactExplanation(), "Computed from household baseline."), 200)));
            }
            if (swaps.size() >= 5) {
                break;
            }
        }
        if (swaps.size() < 3) {
            for (SwapCatalog.CatalogEntry entry : catalog.values()) {
                if (seenIds.add(entry.id())) {
                    swaps.add(swapCatalog.toSwapItem(entry,
                            "Deterministic swap option from household catalog."));
                }
                if (swaps.size() >= 3) {
                    break;
                }
            }
        }

        List<GeneratedPlanResponse.MemberTip> memberTips = (draft.memberTips() != null && !draft.memberTips().isEmpty())
                ? draft.memberTips().stream()
                        .limit(12)
                        .map(t -> new GeneratedPlanResponse.MemberTip(
                                cap(defaultIfBlank(t.memberLabel(), "Household Member"), 50),
                                cap(defaultIfBlank(t.tip(), "Follow Clean-Air Window precautions."), 220)))
                        .toList()
                : List.of(new GeneratedPlanResponse.MemberTip(
                        "Household", "Follow Clean-Air Window guidance for outdoor activity."));

        GeneratedPlanResponse.CommunityAdvisory advisory = new GeneratedPlanResponse.CommunityAdvisory(
                cap(draft.communityAdvisory().en(), 600),
                cap(draft.communityAdvisory().hi(), 600));

        double maxCo2 = roundTwoDecimals(swaps.stream().mapToDouble(GeneratedPlanResponse.SwapItem::weeklyCo2SavedKg).sum());
        double maxPm25 = roundTwoDecimals(swaps.stream().mapToDouble(GeneratedPlanResponse.SwapItem::weeklyPm25AvoidedG).sum());
        double maxCigs = roundTwoDecimals(swaps.stream().mapToDouble(GeneratedPlanResponse.SwapItem::dailyCigaretteReduction).sum());

        return new ValidatedSections(
                routine,
                hacks,
                swaps,
                memberTips,
                advisory,
                new GeneratedPlanResponse.ImpactTotals(maxCo2, maxPm25, maxCigs));
    }

    private String stripCodeFences(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String defaultIfBlank(String value, String fallback) {
        return isBlank(value) ? fallback : value.trim();
    }

    private String cap(String value, int maxLen) {
        String clean = value.trim().replaceAll("\\s+", " ");
        return clean.length() > maxLen ? clean.substring(0, maxLen) : clean;
    }

    private double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public record ValidatedSections(
            List<GeneratedPlanResponse.RoutineWindow> dailyRoutine,
            List<GeneratedPlanResponse.IaqHack> iaqHacks,
            List<GeneratedPlanResponse.SwapItem> swaps,
            List<GeneratedPlanResponse.MemberTip> memberTips,
            GeneratedPlanResponse.CommunityAdvisory communityAdvisory,
            GeneratedPlanResponse.ImpactTotals impactTotals) {}
}
