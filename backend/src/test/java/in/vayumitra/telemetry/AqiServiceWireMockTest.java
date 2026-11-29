package in.vayumitra.telemetry;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import in.vayumitra.api.dto.AqiSnapshot;
import in.vayumitra.config.VayuMitraProperties;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class AqiServiceWireMockTest {

    private static WireMockServer wireMock;
    private AqiService aqiService;

    @BeforeAll
    static void startServer() {
        wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMock.start();
    }

    @AfterAll
    static void stopServer() {
        wireMock.stop();
    }

    @BeforeEach
    void setUp() {
        wireMock.resetAll();
        String base = "http://localhost:" + wireMock.port();
        VayuMitraProperties props = new VayuMitraProperties(
                new VayuMitraProperties.Telemetry(
                        base + "/geocode",
                        base + "/air-quality",
                        base + "/weather",
                        3000,
                        10),
                new VayuMitraProperties.Ai(
                        new VayuMitraProperties.Ai.ProviderConfig("", "gemini", base, 3000, 0.3),
                        new VayuMitraProperties.Ai.ProviderConfig("", "groq", base, 3000, 0.3),
                        10),
                new VayuMitraProperties.RateLimit(30),
                new VayuMitraProperties.Firebase("", "", "", ""),
                new VayuMitraProperties.Engine(
                        22.0, 4.8, 3.0,
                        new VayuMitraProperties.Engine.IndoorFactors(1.0, 0.6, 0.3, 0.15),
                        new VayuMitraProperties.Engine.MemberWeights(1.0, 1.4, 1.5, 1.8, 0.1),
                        Map.of(), Map.of(), Map.of(), Map.of()));

        OpenMeteoClient client = new OpenMeteoClient(RestClient.builder().build(), props);
        aqiService = new AqiService(client);
    }

    @Test
    void shouldReturnAqiSnapshotWhenCityIsValid() {
        wireMock.stubFor(get(urlPathEqualTo("/geocode"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"results":[{"name":"Delhi","country":"India","latitude":28.65,"longitude":77.23,"timezone":"Asia/Kolkata"}]}
                                """)));
        wireMock.stubFor(get(urlPathEqualTo("/air-quality"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "current":{"time":"2026-11-27T18:00","us_aqi":245,"pm2_5":165.4,"pm10":210.0,"nitrogen_dioxide":48.2,"carbon_monoxide":910.0},
                                  "hourly":{"time":["2026-11-27T12:00","2026-11-27T13:00"],"us_aqi":[140,130],"pm2_5":[60.0,55.0]}
                                }
                                """)));
        wireMock.stubFor(get(urlPathEqualTo("/weather"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"current":{"wind_speed_10m":3.5,"relative_humidity_2m":76.0}}
                                """)));

        AqiSnapshot snapshot = aqiService.getCityAqi("Delhi");

        assertThat(snapshot.city()).isEqualTo("Delhi");
        assertThat(snapshot.usAqi()).isEqualTo(245);
        assertThat(snapshot.severity()).isEqualTo(Severity.VERY_UNHEALTHY);
        assertThat(snapshot.hourlyForecast()).hasSize(2);
    }

    @Test
    void shouldThrowCityNotFoundWhenGeocodingReturnsEmpty() {
        wireMock.stubFor(get(urlPathEqualTo("/geocode"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{}")));

        assertThatThrownBy(() -> aqiService.getCityAqi("AtlantisUnknown"))
                .isInstanceOf(CityNotFoundException.class);
    }

    @Test
    void shouldThrowInvalidCityWhenBlank() {
        assertThatThrownBy(() -> aqiService.getCityAqi("   "))
                .isInstanceOf(InvalidCityException.class);
    }

    @Test
    void shouldThrowUpstreamUnavailableWhenAirQualityErrors() {
        wireMock.stubFor(get(urlPathEqualTo("/geocode"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"results":[{"name":"Delhi","country":"India","latitude":28.65,"longitude":77.23,"timezone":"Asia/Kolkata"}]}
                                """)));
        wireMock.stubFor(get(urlPathEqualTo("/air-quality"))
                .willReturn(aResponse().withStatus(503)));

        assertThatThrownBy(() -> aqiService.getCityAqi("Delhi"))
                .isInstanceOf(UpstreamUnavailableException.class);
    }

    @Test
    void shouldReturnAqiByCoordsWithoutGeocoding() {
        wireMock.stubFor(get(urlPathEqualTo("/air-quality"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "current":{"time":"2026-11-28T01:00","us_aqi":155,"pm2_5":62.5,"pm10":95.0,"nitrogen_dioxide":24.0,"carbon_monoxide":450.0},
                                  "hourly":{"time":["2026-11-28T12:00","2026-11-28T13:00"],"us_aqi":[110,105],"pm2_5":[42.0,39.0]}
                                }
                                """)));
        wireMock.stubFor(get(urlPathEqualTo("/weather"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"current":{"wind_speed_10m":4.2,"relative_humidity_2m":68.0}}
                                """)));

        AqiSnapshot snapshot = aqiService.getAqiByCoords(26.8467, 80.9462);

        assertThat(snapshot.city()).isEqualTo("Current Location 26.85, 80.95");
        assertThat(snapshot.country()).isEqualTo("GPS");
        assertThat(snapshot.usAqi()).isEqualTo(155);
        assertThat(snapshot.severity()).isEqualTo(Severity.UNHEALTHY);
    }

    @Test
    void shouldRouteCurrentLocationLabelDirectlyToCoordsLookup() {
        wireMock.stubFor(get(urlPathEqualTo("/air-quality"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "current":{"time":"2026-11-28T01:00","us_aqi":85,"pm2_5":28.0,"pm10":45.0,"nitrogen_dioxide":12.0,"carbon_monoxide":220.0},
                                  "hourly":{"time":[],"us_aqi":[],"pm2_5":[]}
                                }
                                """)));
        wireMock.stubFor(get(urlPathEqualTo("/weather"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"current":{"wind_speed_10m":7.0,"relative_humidity_2m":55.0}}
                                """)));

        AqiSnapshot snapshot = aqiService.getCityAqi("Current Location 26.85, 80.95");

        assertThat(snapshot.country()).isEqualTo("GPS");
        assertThat(snapshot.usAqi()).isEqualTo(85);
    }

    @Test
    void shouldThrowInvalidCityWhenCoordsOutOfRange() {
        assertThatThrownBy(() -> aqiService.getAqiByCoords(95.0, 77.2))
                .isInstanceOf(InvalidCityException.class);
    }
}
