package in.vayumitra.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.api.dto.GeneratedPlanResponse;
import in.vayumitra.api.dto.HouseholdProfileRequest;
import in.vayumitra.config.VayuMitraProperties;
import in.vayumitra.engine.CleanAirWindowFinder;
import in.vayumitra.engine.EmissionEngine;
import in.vayumitra.engine.ExposureCalculator;
import in.vayumitra.engine.SwapCatalog;
import in.vayumitra.engine.VentilationAdvisor;
import in.vayumitra.telemetry.AqiService;
import in.vayumitra.telemetry.Severity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlanOrchestratorTest {

    @Mock
    private AqiService aqiService;

    @Mock
    private GeminiClient geminiClient;

    @Mock
    private GroqClient groqClient;

    private PlanOrchestrator orchestrator;
    private HouseholdProfileRequest sampleProfile;

    @BeforeEach
    void setUp() {
        VayuMitraProperties props = new VayuMitraProperties(
                new VayuMitraProperties.Telemetry("", "", "", 3000, 10),
                new VayuMitraProperties.Ai(
                        new VayuMitraProperties.Ai.ProviderConfig("gem-key", "gemini-2.5-flash", "", 3000, 0.3),
                        new VayuMitraProperties.Ai.ProviderConfig("groq-key", "llama-3.3-70b-versatile", "", 3000, 0.3),
                        10),
                new VayuMitraProperties.RateLimit(30),
                new VayuMitraProperties.Firebase("", "", "", ""),
                new VayuMitraProperties.Engine(
                        22.0, 4.8, 3.0,
                        new VayuMitraProperties.Engine.IndoorFactors(1.0, 0.6, 0.3, 0.15),
                        new VayuMitraProperties.Engine.MemberWeights(1.0, 1.4, 1.5, 1.8, 0.1),
                        Map.of("PETROL_CAR", 0.21, "PUBLIC_TRANSIT", 0.045, "EV", 0.065, "WFH", 0.0),
                        Map.of("PETROL_CAR", 0.035, "PUBLIC_TRANSIT", 0.008, "EV", 0.012, "WFH", 0.0),
                        Map.of("LPG", 7.5, "INDUCTION", 4.0),
                        Map.of("LPG", 1.2, "INDUCTION", 0.1)));

        EmissionEngine emissionEngine = new EmissionEngine(props);
        SwapCatalog swapCatalog = new SwapCatalog(emissionEngine);

        orchestrator = new PlanOrchestrator(
                new PromptSanitizer(),
                aqiService,
                emissionEngine,
                new ExposureCalculator(props),
                new CleanAirWindowFinder(),
                new VentilationAdvisor(),
                swapCatalog,
                new PromptBuilder(),
                geminiClient,
                groqClient,
                new PlanValidator(new ObjectMapper(), swapCatalog),
                new RuleBasedPlanFactory());

        AqiSnapshot snapshot = new AqiSnapshot(
                "Delhi", "India", 28.65, 77.23, 210, 120.0, 180.0, 45.0, 750.0,
                Severity.VERY_UNHEALTHY, "2026-11-27T18:00", 3.2, 78.0, List.of(), "Open-Meteo", "Estimate");
        when(aqiService.getCityAqi("Delhi")).thenReturn(snapshot);

        sampleProfile = new HouseholdProfileRequest(
                "Delhi",
                List.of(new HouseholdProfileRequest.MemberInput(HouseholdProfileRequest.MemberType.ADULT, false)),
                HouseholdProfileRequest.CommuteMode.PETROL_CAR,
                20.0,
                HouseholdProfileRequest.CookingFuel.LPG,
                false,
                18.0,
                HouseholdProfileRequest.BudgetTier.MEDIUM,
                HouseholdProfileRequest.Language.EN);
    }

    @Test
    void shouldUseGeminiAndOverwriteNumbersFromEngine() {
        when(geminiClient.isConfigured()).thenReturn(true);
        when(geminiClient.modelName()).thenReturn("gemini-2.5-flash");
        when(geminiClient.generateJson(anyString(), anyString())).thenReturn(validAiJson());

        GeneratedPlanResponse response = orchestrator.generatePlan(sampleProfile);

        assertThat(response.pipelineMeta().tier()).isEqualTo("TIER_1_GEMINI");
        assertThat(response.dailyRoutine()).hasSize(4);
        assertThat(response.swaps()).isNotEmpty();
        assertThat(response.swaps().getFirst().weeklyCo2SavedKg()).isCloseTo(9.9, org.assertj.core.api.Assertions.within(0.1));
    }

    @Test
    void shouldFallbackToGroqWhenGeminiReturnsMalformedJson() {
        when(geminiClient.isConfigured()).thenReturn(true);
        when(geminiClient.generateJson(anyString(), anyString())).thenReturn("{not-valid-json");
        when(groqClient.isConfigured()).thenReturn(true);
        when(groqClient.modelName()).thenReturn("llama-3.3-70b-versatile");
        when(groqClient.generateJson(anyString(), anyString())).thenReturn(validAiJson());

        GeneratedPlanResponse response = orchestrator.generatePlan(sampleProfile);

        assertThat(response.pipelineMeta().tier()).isEqualTo("TIER_2_GROQ");
        assertThat(response.pipelineMeta().modelUsed()).isEqualTo("llama-3.3-70b-versatile");
    }

    @Test
    void shouldFallbackToRuleBasedWhenBothModelsFail() {
        when(geminiClient.isConfigured()).thenReturn(true);
        when(geminiClient.generateJson(anyString(), anyString())).thenThrow(new RuntimeException("429 Too Many Requests"));
        when(groqClient.isConfigured()).thenReturn(true);
        when(groqClient.generateJson(anyString(), anyString())).thenThrow(new RuntimeException("503 Unavailable"));

        GeneratedPlanResponse response = orchestrator.generatePlan(sampleProfile);

        assertThat(response.pipelineMeta().tier()).isEqualTo("TIER_3_RULE_BASED");
        assertThat(response.dailyRoutine()).hasSize(4);
        assertThat(response.iaqHacks()).hasSizeGreaterThanOrEqualTo(5);
        assertThat(response.communityAdvisory().hi()).isNotBlank();
    }

    private String validAiJson() {
        return """
                {
                  "dailyRoutine": [
                    {"windowName":"Morning Inversion","timeRange":"06:00-09:00","actions":["Keep windows shut"],"directImpact":"Lower dose","riskNote":"Inversion"},
                    {"windowName":"Midday","timeRange":"13:00-15:00","actions":["Run errands"],"directImpact":"Lower AQI","riskNote":"Check pill"},
                    {"windowName":"Evening Traffic Peak","timeRange":"18:00-20:00","actions":["Avoid main roads"],"directImpact":"Avoid peak","riskNote":"Traffic"},
                    {"windowName":"Night","timeRange":"22:00-06:00","actions":["Seal gaps"],"directImpact":"Sleep safe","riskNote":"Stagnation"}
                  ],
                  "iaqHacks": [
                    {"title":"Wet mopping","tier":"ZERO_COST","whyItWorks":"Stops dust","estimatedCostInr":0},
                    {"title":"No incense","tier":"ZERO_COST","whyItWorks":"Cuts smoke","estimatedCostInr":0},
                    {"title":"Door seals","tier":"LOW_COST","whyItWorks":"Blocks leaks","estimatedCostInr":300},
                    {"title":"N95 masks","tier":"LOW_COST","whyItWorks":"Filters PM2.5","estimatedCostInr":400},
                    {"title":"DIY fan filter","tier":"LOW_COST","whyItWorks":"Scrubs room","estimatedCostInr":2500}
                  ],
                  "selectedSwaps": [
                    {"id":"CAR_TO_PUBLIC_TRANSIT","impactExplanation":"Metro avoids tailpipe exhaust."},
                    {"id":"WFH_ONE_DAY","impactExplanation":"Eliminates one commute."},
                    {"id":"NO_WASTE_BURNING","impactExplanation":"Cuts local smoke."}
                  ],
                  "memberTips": [
                    {"memberLabel":"Member 1","tip":"Wear N95 outdoors."}
                  ],
                  "communityAdvisory": {
                    "en": "Avoid waste burning and plan errands in clean hours.",
                    "hi": "कचरा न जलाएं और स्वच्छ समय में बाहर जाएं।"
                  }
                }
                """;
    }
}
