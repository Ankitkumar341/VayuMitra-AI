package in.vayumitra.route;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/routes")
public class CleanRouteController {

    private final CleanRouteService cleanRouteService;

    public CleanRouteController(CleanRouteService cleanRouteService) {
        this.cleanRouteService = cleanRouteService;
    }

    @PostMapping("/cleanest")
    public CleanRouteDtos.CleanRouteResponse findCleanest(@Valid @RequestBody CleanRouteDtos.CleanRouteRequest request) {
        return cleanRouteService.findCleanestRoute(request);
    }
}
