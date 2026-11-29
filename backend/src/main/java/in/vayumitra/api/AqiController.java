package in.vayumitra.api;

import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.telemetry.AqiService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AqiController {

    private final AqiService aqiService;

    public AqiController(AqiService aqiService) {
        this.aqiService = aqiService;
    }

    @GetMapping("/aqi")
    public AqiSnapshot getAqi(@RequestParam(name = "city", required = false) String city) {
        return aqiService.getCityAqi(city);
    }

    @GetMapping("/aqi/by-coords")
    public AqiSnapshot getAqiByCoords(
            @RequestParam(name = "lat") double lat,
            @RequestParam(name = "lon") double lon) {
        return aqiService.getAqiByCoords(lat, lon);
    }
}
