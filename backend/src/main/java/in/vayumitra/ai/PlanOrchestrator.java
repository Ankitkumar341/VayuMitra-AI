package in.vayumitra.ai;

import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.api.dto.GeneratedPlanResponse;
import in.vayumitra.api.dto.GroundedPlanContext;
import in.vayumitra.api.dto.HouseholdProfileRequest;
import in.vayumitra.config.CacheConfig;
import in.vayumitra.engine.CleanAirWindowFinder;
import in.vayumitra.engine.EmissionEngine;
import in.vayumitra.engine.ExposureCalculator;
import in.vayumitra.engine.SwapCatalog;
import in.vayumitra.engine.VentilationAdvisor;
import in.vayumitra.telemetry.AqiService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
public class PlanOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(PlanOrchestrator.class);

    private final PromptSanitizer sanitizer;
    private final AqiService aqiService;
    private final EmissionEngine emissionEngine;
    private final ExposureCalculator exposureCalculator;
    private final CleanAirWindowFinder windowFinder;
    private final VentilationAdvisor ventilationAdvisor;
    private final SwapCatalog swapCatalog;
    private final PromptBuilder promptBuilder;
    private final GeminiClient geminiClient;
    private final GroqClient groqClient;
    private final PlanValidator planValidator;
    private final RuleBasedPlanFactory ruleBasedFactory;

    public PlanOrchestrator(
            PromptSanitizer sanitizer,
            AqiService aqiService,
            EmissionEngine emissionEngine,
            ExposureCalculator exposureCalculator,
            CleanAirWindowFinder windowFinder,
            VentilationAdvisor ventilationAdvisor,
            SwapCatalog swapCatalog,
            PromptBuilder promptBuilder,
            GeminiClient geminiClient,
            GroqClient groqClient,
            PlanValidator planValidator,
            RuleBasedPlanFactory ruleBasedFactory) {
        this.sanitizer = sanitizer;
        this.aqiService = aqiService;
        this.emissionEngine = emissionEngine;
        this.exposureCalculator = exposureCalculator;
        this.windowFinder = windowFinder;
        this.ventilationAdvisor = ventilationAdvisor;
        this.swapCatalog = swapCatalog;
        this.promptBuilder = promptBuilder;
        this.geminiClient = geminiClient;
        this.groqClient = groqClient;
        this.planValidator = planValidator;
        this.ruleBasedFactory = ruleBasedFactory;
    }

    public GroundedPlanContext ground(HouseholdProfileRequest rawProfile) {
        HouseholdProfileRequest profile = sanitizer.sanitize(rawProfile);
        AqiSnapshot aqi = aqiService.getCityAqi(profile.city());
        GroundedPlanContext.EmissionBaseline baseline = emissionEngine.calculateBaseline(profile);
        GroundedPlanContext.ExposureSummary exposure = exposureCalculator.calculateExposure(aqi, profile);
        GroundedPlanContext.CleanAirWindows windows = windowFinder.analyze(aqi);
        GroundedPlanContext.VentilationAdvice ventilation = ventilationAdvisor.advise(aqi, profile);
        return new GroundedPlanContext(aqi, baseline, exposure, windows, ventilation);
    }

    @Cacheable(cacheNames = CacheConfig.PLAN_CACHE, key = "#rawProfile")
    public GeneratedPlanResponse generatePlan(HouseholdProfileRequest rawProfile) {
        long startNanos = System.nanoTime();
        HouseholdProfileRequest profile = sanitizer.sanitize(rawProfile);
        GroundedPlanContext context = ground(profile);
        List<SwapCatalog.CatalogEntry> catalog = swapCatalog.applicableSwaps(profile);

        String systemPrompt = promptBuilder.systemPrompt();
        String userPrompt = promptBuilder.buildUserPrompt(profile, context, catalog);

        AiPlanDraft draft = null;
        String tier = "TIER_3_RULE_BASED";
        String modelUsed = "deterministic-rule-engine";

        if (geminiClient.isConfigured()) {
            draft = tryGeminiWithRetry(systemPrompt, userPrompt);
            if (draft != null) {
                tier = "TIER_1_GEMINI";
                modelUsed = geminiClient.modelName();
            }
        }

        if (draft == null && groqClient.isConfigured()) {
            draft = tryGroq(systemPrompt, userPrompt);
            if (draft != null) {
                tier = "TIER_2_GROQ";
                modelUsed = groqClient.modelName();
            }
        }

        if (draft == null) {
            draft = ruleBasedFactory.createDraft(profile, context, catalog);
        }

        PlanValidator.ValidatedSections validated = planValidator.materializeWithEngineNumbers(draft, profile, context);
        long latencyMs = (System.nanoTime() - startNanos) / 1_000_000L;

        GeneratedPlanResponse.PipelineMeta meta = new GeneratedPlanResponse.PipelineMeta(
                modelUsed,
                tier,
                latencyMs,
                promptBuilder.summarizeContext(profile, context),
                List.of(
                        context.exposure().formulaDescription(),
                        "Weekly CO2 saved (kg) = affected_km * (EF_current - EF_new)",
                        "Required Purifier CADR (m3/h) = room_volume_m3 * 4.8 ACH"));

        return new GeneratedPlanResponse(
                context.aqi(),
                context.exposure(),
                context.windows(),
                context.ventilation(),
                validated.dailyRoutine(),
                validated.iaqHacks(),
                validated.swaps(),
                validated.memberTips(),
                validated.communityAdvisory(),
                validated.impactTotals(),
                meta);
    }

    private AiPlanDraft tryGeminiWithRetry(String systemPrompt, String userPrompt) {
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                String json = geminiClient.generateJson(systemPrompt, userPrompt);
                return planValidator.parseAndValidate(json);
            } catch (Exception ex) {
                log.warn("Gemini attempt {} failed: {}", attempt, ex.getMessage());
            }
        }
        return null;
    }

    private AiPlanDraft tryGroq(String systemPrompt, String userPrompt) {
        try {
            String json = groqClient.generateJson(systemPrompt, userPrompt);
            return planValidator.parseAndValidate(json);
        } catch (Exception ex) {
            log.warn("Groq fallback failed: {}", ex.getMessage());
            return null;
        }
    }
}
