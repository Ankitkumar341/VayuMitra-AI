package in.vayumitra.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.api.dto.GroundedPlanContext;
import in.vayumitra.api.dto.HouseholdProfileRequest;
import in.vayumitra.api.dto.PurifierSizeRequest;
import in.vayumitra.api.dto.PurifierSizeResponse;
import in.vayumitra.config.VayuMitraProperties;
import in.vayumitra.telemetry.Severity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EmissionAndExposureEngineTest {

    private EmissionEngine emissionEngine;
    private ExposureCalculator exposureCalculator;
    private SwapCatalog swapCatalog;
    private CleanAirWindowFinder windowFinder;
    private VentilationAdvisor ventilationAdvisor;
    private PurifierSizing purifierSizing;

    @BeforeEach
    void setUp() {
        VayuMitraProperties props = new VayuMitraProperties(
                new VayuMitraProperties.Telemetry("", "", "", 3000, 10),
                new VayuMitraProperties.Ai(
                        new VayuMitraProperties.Ai.ProviderConfig("", "gemini", "", 3000, 0.3),
                        new VayuMitraProperties.Ai.ProviderConfig("", "groq", "", 3000, 0.3),
                        10),
                new VayuMitraProperties.RateLimit(30),
                new VayuMitraProperties.Firebase("", "", "", ""),
                new VayuMitraProperties.Engine(
                        22.0,
                        4.8,
                        3.0,
                        new VayuMitraProperties.Engine.IndoorFactors(1.0, 0.6, 0.3, 0.15),
                        new VayuMitraProperties.Engine.MemberWeights(1.0, 1.4, 1.5, 1.8, 0.1),
                        Map.of(
                                "PETROL_CAR", 0.21,
                                "TWO_WHEELER", 0.08,
                                "PUBLIC_TRANSIT", 0.045,
                                "EV", 0.065,
                                "WALK_CYCLE", 0.0,
                                "WFH", 0.0),
                        Map.of(
                                "PETROL_CAR", 0.035,
                                "TWO_WHEELER", 0.025,
                                "PUBLIC_TRANSIT", 0.008,
                                "EV", 0.012,
                                "WALK_CYCLE", 0.0,
                                "WFH", 0.0),
                        Map.of(
                                "BIOMASS", 18.0,
                                "LPG", 7.5,
                                "PNG", 6.2,
                                "INDUCTION", 4.0),
                        Map.of(
                                "BIOMASS", 22.0,
                                "LPG", 1.2,
                                "PNG", 0.8,
                                "INDUCTION", 0.1)));

        emissionEngine = new EmissionEngine(props);
        exposureCalculator = new ExposureCalculator(props);
        swapCatalog = new SwapCatalog(emissionEngine);
        windowFinder = new CleanAirWindowFinder();
        ventilationAdvisor = new VentilationAdvisor();
        purifierSizing = new PurifierSizing(props);
    }

    @ParameterizedTest
    @CsvSource({
            "PETROL_CAR, 20.0, LPG, 21.0, 7.5, 28.5",
            "TWO_WHEELER, 10.0, PNG, 4.0, 6.2, 10.2",
            "EV, 30.0, INDUCTION, 9.75, 4.0, 13.75",
            "WFH, 0.0, BIOMASS, 0.0, 18.0, 18.0"
    })
    void shouldComputeWeeklyEmissionBaselineDeterministically(
            HouseholdProfileRequest.CommuteMode commuteMode,
            double kmPerDay,
            HouseholdProfileRequest.CookingFuel fuel,
            double expectedCommuteCo2,
            double expectedCookingCo2,
            double expectedTotalCo2) {
        HouseholdProfileRequest profile = new HouseholdProfileRequest(
                "Delhi",
                List.of(new HouseholdProfileRequest.MemberInput(HouseholdProfileRequest.MemberType.ADULT, false)),
                commuteMode,
                kmPerDay,
                fuel,
                false,
                16.0,
                HouseholdProfileRequest.BudgetTier.MEDIUM,
                HouseholdProfileRequest.Language.EN);

        GroundedPlanContext.EmissionBaseline baseline = emissionEngine.calculateBaseline(profile);

        assertThat(baseline.weeklyCommuteCo2Kg()).isCloseTo(expectedCommuteCo2, within(0.05));
        assertThat(baseline.weeklyCookingCo2Kg()).isCloseTo(expectedCookingCo2, within(0.05));
        assertThat(baseline.totalWeeklyCo2Kg()).isCloseTo(expectedTotalCo2, within(0.05));
    }

    @ParameterizedTest
    @CsvSource({
            "25, GOOD",
            "75, MODERATE",
            "125, UNHEALTHY_SENSITIVE",
            "175, UNHEALTHY",
            "250, VERY_UNHEALTHY",
            "350, SEVERE"
    })
    void shouldMapUsAqiToExpectedSeverity(int aqi, Severity expected) {
        assertThat(Severity.fromUsAqi(aqi)).isEqualTo(expected);
    }

    @Test
    void shouldReduceExposureAfterPlanAndWeightAsthmaHigher() {
        AqiSnapshot aqi = new AqiSnapshot(
                "Delhi", "India", 28.6, 77.2, 240, 150.0, 200.0, 40.0, 800.0,
                Severity.VERY_UNHEALTHY, "2026-11-27T18:00", 3.0, 80.0, List.of(), "Open-Meteo", "Disclaimer");

        HouseholdProfileRequest profile = new HouseholdProfileRequest(
                "Delhi",
                List.of(
                        new HouseholdProfileRequest.MemberInput(HouseholdProfileRequest.MemberType.CHILD, true),
                        new HouseholdProfileRequest.MemberInput(HouseholdProfileRequest.MemberType.ADULT, false)),
                HouseholdProfileRequest.CommuteMode.PETROL_CAR,
                20.0,
                HouseholdProfileRequest.CookingFuel.LPG,
                false,
                20.0,
                HouseholdProfileRequest.BudgetTier.LOW,
                HouseholdProfileRequest.Language.EN);

        GroundedPlanContext.ExposureSummary summary = exposureCalculator.calculateExposure(aqi, profile);

        assertThat(summary.householdAvgCigarettesAfterPlan())
                .isLessThan(summary.householdAvgCigarettesNow());
        assertThat(summary.members().get(0).riskWeight())
                .isGreaterThan(summary.members().get(1).riskWeight());
    }

    @Test
    void shouldFindBestAndWorstCleanAirWindowsAndDetectStagnation() {
        List<AqiSnapshot.HourlyAqiPoint> points = List.of(
                new AqiSnapshot.HourlyAqiPoint("2026-11-27T07:00", 240, 130.0),
                new AqiSnapshot.HourlyAqiPoint("2026-11-27T08:00", 230, 125.0),
                new AqiSnapshot.HourlyAqiPoint("2026-11-27T13:00", 110, 45.0),
                new AqiSnapshot.HourlyAqiPoint("2026-11-27T14:00", 100, 40.0),
                new AqiSnapshot.HourlyAqiPoint("2026-11-27T20:00", 280, 160.0),
                new AqiSnapshot.HourlyAqiPoint("2026-11-27T21:00", 290, 170.0));
        AqiSnapshot aqi = new AqiSnapshot(
                "Delhi", "India", 28.6, 77.2, 240, 150.0, 200.0, 40.0, 800.0,
                Severity.VERY_UNHEALTHY, "2026-11-27T18:00", 2.5, 82.0, points, "Open-Meteo", "Disclaimer");

        GroundedPlanContext.CleanAirWindows windows = windowFinder.analyze(aqi);

        assertThat(windows.bestWindow().startTime()).isEqualTo("13:00");
        assertThat(windows.worstWindow().startTime()).isEqualTo("20:00");
        assertThat(windows.overnightStagnationRisk()).isTrue();
    }

    @Test
    void shouldCalculateRequiredPurifierCadrFromVolume() {
        PurifierSizeResponse response = purifierSizing.calculate(
                new PurifierSizeRequest(20.0, 3.0, HouseholdProfileRequest.BudgetTier.MEDIUM));

        assertThat(response.volumeM3()).isEqualTo(60.0);
        assertThat(response.requiredCadrM3h()).isEqualTo(288.0);
    }
}
