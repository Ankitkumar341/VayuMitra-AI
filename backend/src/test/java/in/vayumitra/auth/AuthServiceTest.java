package in.vayumitra.auth;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import com.google.firebase.auth.UserRecord;
import in.vayumitra.config.VayuMitraProperties;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

class AuthServiceTest {

    private static WireMockServer wireMock;
    private FirebaseAuth firebaseAuth;
    private AuthService authService;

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
        firebaseAuth = mock(FirebaseAuth.class);
        VayuMitraProperties props = new VayuMitraProperties(
                new VayuMitraProperties.Telemetry("", "", "", 3000, 10),
                new VayuMitraProperties.Ai(
                        new VayuMitraProperties.Ai.ProviderConfig("", "gemini", "", 3000, 0.3),
                        new VayuMitraProperties.Ai.ProviderConfig("", "groq", "", 3000, 0.3),
                        10),
                new VayuMitraProperties.RateLimit(30),
                new VayuMitraProperties.Firebase("test-web-key", "test-proj", "", ""),
                new VayuMitraProperties.Engine(
                        22.0, 4.8, 3.0,
                        new VayuMitraProperties.Engine.IndoorFactors(1.0, 0.6, 0.3, 0.15),
                        new VayuMitraProperties.Engine.MemberWeights(1.0, 1.4, 1.5, 1.8, 0.1),
                        Map.of(), Map.of(), Map.of(), Map.of()));

        String signInUrl = "http://localhost:" + wireMock.port() + "/signInWithPassword";
        authService = new AuthService(Optional.of(firebaseAuth), RestClient.builder().build(), props, signInUrl);
    }

    @Test
    void shouldCreateUnverifiedUserAndReturnVerificationLinkOnSignup() throws Exception {
        UserRecord user = mock(UserRecord.class);
        when(user.getUid()).thenReturn("uid-123");
        when(user.getEmail()).thenReturn("ankit@example.com");
        when(user.getDisplayName()).thenReturn("Ankit");
        when(firebaseAuth.createUser(any(UserRecord.CreateRequest.class))).thenReturn(user);
        when(firebaseAuth.generateEmailVerificationLink("ankit@example.com"))
                .thenReturn("https://verify.example.com/oob?code=abc");

        AuthDtos.AuthResponse resp = authService.signup(
                new AuthDtos.SignupRequest("Ankit", "ankit@example.com", "StrongPass123"));

        assertThat(resp.uid()).isEqualTo("uid-123");
        assertThat(resp.emailVerified()).isFalse();
        assertThat(resp.verificationLink()).contains("verify.example.com");
    }

    @Test
    void shouldRejectLoginWith403WhenEmailIsNotVerified() throws Exception {
        wireMock.stubFor(post(urlPathEqualTo("/signInWithPassword"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"idToken\":\"mock-id-token\",\"email\":\"ankit@example.com\",\"localId\":\"uid-123\"}")));

        FirebaseToken token = mock(FirebaseToken.class);
        when(token.isEmailVerified()).thenReturn(false);
        when(firebaseAuth.verifyIdToken("mock-id-token")).thenReturn(token);

        assertThatThrownBy(() -> authService.login(new AuthDtos.LoginRequest(null, "ankit@example.com", "StrongPass123")))
                .isInstanceOf(AuthException.class)
                .satisfies(ex -> {
                    AuthException authEx = (AuthException) ex;
                    assertThat(authEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(authEx.getErrorCode()).isEqualTo("EMAIL_NOT_VERIFIED");
                });
    }

    @Test
    void shouldAllowLoginWhenEmailIsVerified() throws Exception {
        FirebaseToken token = mock(FirebaseToken.class);
        when(token.isEmailVerified()).thenReturn(true);
        when(token.getUid()).thenReturn("uid-123");
        when(token.getEmail()).thenReturn("ankit@example.com");
        when(token.getName()).thenReturn("Ankit");
        when(firebaseAuth.verifyIdToken("verified-id-token")).thenReturn(token);

        AuthDtos.AuthResponse resp = authService.login(new AuthDtos.LoginRequest("verified-id-token", null, null));

        assertThat(resp.uid()).isEqualTo("uid-123");
        assertThat(resp.emailVerified()).isTrue();
        assertThat(resp.idToken()).isEqualTo("verified-id-token");
    }
}
