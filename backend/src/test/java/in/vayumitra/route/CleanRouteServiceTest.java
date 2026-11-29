package in.vayumitra.route;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.telemetry.AqiService;
import in.vayumitra.telemetry.Severity;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CleanRouteServiceTest {

    @Test
    void scoresFastestVsCleanestRouteFromOsrmAndOpenMeteo() {
        AqiService aqiService = mock(AqiService.class);
        when(aqiService.getAqiByCoords(anyDouble(), anyDouble()))
                .thenReturn(new AqiSnapshot(
                        "Delhi",
                        "India",
                        28.65,
                        77.23,
                        245,
                        160.0,
                        180.0,
                        42.0,
                        1.2,
                        Severity.VERY_UNHEALTHY,
                        "2026-11-29T01:00",
                        3.5,
                        78.0,
                        List.of(),
                        "Open-Meteo",
                        "Modelled"));

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        String osrmJson = """
                {
                  "code": "Ok",
                  "routes": [
                    {
                      "distance": 8400,
                      "duration": 1320,
                      "geometry": { "coordinates": [[77.20, 28.65], [77.23, 28.63]] },
                      "legs": [{
                        "steps": [
                          { "distance": 7000, "duration": 700, "name": "Outer Ring Road", "ref": "NH44" },
                          { "distance": 1400, "duration": 620, "name": "Park Lane", "ref": "" }
                        ]
                      }]
                    },
                    {
                      "distance": 8900,
                      "duration": 1560,
                      "geometry": { "coordinates": [[77.20, 28.65], [77.21, 28.64], [77.23, 28.63]] },
                      "legs": [{
                        "steps": [
                          { "distance": 8900, "duration": 1560, "name": "Lodhi Colony Road", "ref": "" }
                        ]
                      }]
                    }
                  ]
                }
                """;

        server.expect(requestTo(
                "https://osrm.test/driving/77.20000,28.65000;77.23000,28.63000?alternatives=true&overview=full&geometries=geojson&steps=true"))
                .andRespond(withSuccess(osrmJson, MediaType.APPLICATION_JSON));
        server.expect(requestTo(
                "https://osrm.test/driving/77.20000,28.65000;77.20723,28.62835;77.23000,28.63000?alternatives=false&overview=full&geometries=geojson&steps=true"))
                .andRespond(withSuccess("{\"code\":\"Ok\",\"routes\":[]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(
                "https://osrm.test/driving/77.20000,28.65000;77.22277,28.65165;77.23000,28.63000?alternatives=false&overview=full&geometries=geojson&steps=true"))
                .andRespond(withSuccess("{\"code\":\"Ok\",\"routes\":[]}", MediaType.APPLICATION_JSON));

        CleanRouteService service = new CleanRouteService(aqiService, builder.build(), "https://osrm.test");
        CleanRouteDtos.CleanRouteResponse res = service.findCleanestRoute(
                new CleanRouteDtos.CleanRouteRequest(28.65, 77.20, "Delhi", 28.63, 77.23, "Connaught Place", "TWO_WHEELER"));

        assertEquals(20, res.fastestRoute().durationMin());
        assertEquals(2, res.allRoutes().size());
        assertTrue(res.cleanestRoute().estimatedInhaledUg() < res.fastestRoute().estimatedInhaledUg());
        assertTrue(res.reductionPercent() > 0);
        assertEquals(2, res.cleanestRoute().coordinates().get(0).size());
        server.verify();
    }
}
