package in.vayumitra.api;

import in.vayumitra.ai.PlanOrchestrator;
import in.vayumitra.api.dto.GeneratedPlanResponse;
import in.vayumitra.api.dto.GroundedPlanContext;
import in.vayumitra.api.dto.HouseholdProfileRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class PlanController {

    private final PlanOrchestrator planOrchestrator;

    public PlanController(PlanOrchestrator planOrchestrator) {
        this.planOrchestrator = planOrchestrator;
    }

    @PostMapping("/plans/ground")
    public GroundedPlanContext groundPlan(@Valid @RequestBody HouseholdProfileRequest request) {
        return planOrchestrator.ground(request);
    }

    @PostMapping("/generate-plan")
    public GeneratedPlanResponse generatePlan(@Valid @RequestBody HouseholdProfileRequest request) {
        return planOrchestrator.generatePlan(request);
    }
}
