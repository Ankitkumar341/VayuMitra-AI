package in.vayumitra.api;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import in.vayumitra.telemetry.InvalidCityException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class TtsServiceTest {

    private static WireMockServer wireMock;
    private TtsService ttsService;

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
        String base = "http://localhost:" + wireMock.port() + "/tts?ie=UTF-8";
        ttsService = new TtsService(RestClient.builder().build(), base);
    }

    @Test
    void shouldReturnAudioBytesForSupportedRegionalLanguage() {
        byte[] sampleMp3 = new byte[] {0x49, 0x44, 0x33, 0x03};
        wireMock.stubFor(get(urlPathEqualTo("/tts"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "audio/mpeg")
                        .withBody(sampleMp3)));

        byte[] result = ttsService.synthesize("ta", "Delhi air quality brief");

        assertThat(result).isEqualTo(sampleMp3);
    }

    @Test
    void shouldRejectUnsupportedLanguageCode() {
        assertThatThrownBy(() -> ttsService.synthesize("xx", "Hello"))
                .isInstanceOf(InvalidCityException.class);
    }

    @Test
    void shouldRejectBlankText() {
        assertThatThrownBy(() -> ttsService.synthesize("hi", "   "))
                .isInstanceOf(InvalidCityException.class);
    }
}
