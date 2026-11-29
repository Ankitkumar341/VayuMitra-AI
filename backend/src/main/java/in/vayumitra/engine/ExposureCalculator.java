package in.vayumitra.engine;

import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.api.dto.GroundedPlanContext;
import in.vayumitra.api.dto.HouseholdProfileRequest;
import in.vayumitra.config.VayuMitraProperties;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ExposureCalculator {

    private final VayuMitraProperties properties;

    public ExposureCalculator(VayuMitraProperties properties) {
        this.properties = properties;
    }

    public GroundedPlanContext.ExposureSummary calculateExposure(
            AqiSnapshot aqi, HouseholdProfileRequest profile) {
        double divisor = properties.engine().cigarettePm25Divisor();
        VayuMitraProperties.Engine.IndoorFactors indoor = properties.engine().indoorFactors();

        // Approximate 24h dose: 75% time indoors with current attenuation + 25% ambient/commute exposure.
        double currentIndoorFactor = profile.hasAirPurifier()
                ? indoor.closedWithPurifier()
                : indoor.closedNoPurifier();
        double currentEffectivePm25 = aqi.pm25() * (0.75 * currentIndoorFactor + 0.25 * 1.0);

        // After-plan assumes sealed windows during peak hours, clean-air window timing, and N95 outdoors.
        double afterPlanIndoorFactor = profile.hasAirPurifier()
                ? indoor.closedWithPurifier()
                : Math.min(indoor.closedNoPurifier(), 0.45);
        double afterPlanEffectivePm25 = aqi.pm25() * (0.75 * afterPlanIndoorFactor + 0.25 * indoor.n95Outdoors());

        long extraFlags = Math.max(0, countVulnerableFlags(profile.members()) - 1);
        double extraWeight = extraFlags * properties.engine().memberWeights().extraFlagIncrement();

        List<GroundedPlanContext.MemberExposure> memberExposures = new ArrayList<>();
        double totalNow = 0.0;
        double totalAfter = 0.0;

        for (int i = 0; i < profile.members().size(); i++) {
            HouseholdProfileRequest.MemberInput member = profile.members().get(i);
            double weight = baseRiskWeight(member) + extraWeight;
            // Weight prioritizes advice; cigarette-equivalent dose scales with effective PM2.5 / 22 ug/m3.
            double cigsNow = roundTwoDecimals(currentEffectivePm25 / divisor);
            double cigsAfter = roundTwoDecimals(afterPlanEffectivePm25 / divisor);

            totalNow += cigsNow;
            totalAfter += cigsAfter;
            memberExposures.add(new GroundedPlanContext.MemberExposure(
                    i + 1,
                    member.type().name(),
                    member.hasAsthma(),
                    roundTwoDecimals(weight),
                    cigsNow,
                    cigsAfter));
        }

        int count = Math.max(1, memberExposures.size());
        String formula = String.format(
                "Cigarette-equivalents/day ≈ Effective PM2.5 / %.1f µg/m³ (Berkeley Earth rule of thumb; estimate only)",
                divisor);

        return new GroundedPlanContext.ExposureSummary(
                formula,
                roundTwoDecimals(totalNow / count),
                roundTwoDecimals(totalAfter / count),
                memberExposures);
    }

    private double baseRiskWeight(HouseholdProfileRequest.MemberInput member) {
        VayuMitraProperties.Engine.MemberWeights weights = properties.engine().memberWeights();
        double base = switch (member.type()) {
            case ADULT -> weights.adult();
            case ELDERLY -> weights.elderly();
            case CHILD -> weights.child();
        };
        if (member.hasAsthma()) {
            return Math.max(base, weights.asthma());
        }
        return base;
    }

    private long countVulnerableFlags(List<HouseholdProfileRequest.MemberInput> members) {
        return members.stream()
                .filter(m -> m.hasAsthma()
                        || m.type() == HouseholdProfileRequest.MemberType.CHILD
                        || m.type() == HouseholdProfileRequest.MemberType.ELDERLY)
                .count();
    }

    private double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
