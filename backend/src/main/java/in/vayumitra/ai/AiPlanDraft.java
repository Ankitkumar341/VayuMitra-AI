package in.vayumitra.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AiPlanDraft(
        List<RoutineDraft> dailyRoutine,
        List<HackDraft> iaqHacks,
        List<SwapSelection> selectedSwaps,
        List<MemberTipDraft> memberTips,
        AdvisoryDraft communityAdvisory) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RoutineDraft(
            String windowName,
            String timeRange,
            List<String> actions,
            String directImpact,
            String riskNote) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record HackDraft(
            String title,
            String tier,
            String whyItWorks,
            int estimatedCostInr) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SwapSelection(
            String id,
            String impactExplanation) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MemberTipDraft(
            String memberLabel,
            String tip) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AdvisoryDraft(
            String en,
            String hi) {}
}
