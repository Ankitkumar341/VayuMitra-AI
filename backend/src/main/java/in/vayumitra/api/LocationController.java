package in.vayumitra.api;

import in.vayumitra.telemetry.OpenMeteoClient;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/locations")
public class LocationController {

    private final OpenMeteoClient openMeteoClient;

    public LocationController(OpenMeteoClient openMeteoClient) {
        this.openMeteoClient = openMeteoClient;
    }

    @GetMapping("/search")
    public List<OpenMeteoClient.LocationSuggestion> search(@RequestParam("q") String query) {
        return openMeteoClient.searchLocations(query);
    }
}
