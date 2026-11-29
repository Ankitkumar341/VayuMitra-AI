package in.vayumitra.auth;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerSecurityTest {

    @TestConfiguration
    static class MockFirebaseConfig {
        @Bean
        @Primary
        FirebaseAuth testFirebaseAuth() {
            return mock(FirebaseAuth.class);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Optional<FirebaseAuth> firebaseAuth;

    @Test
    void shouldReturn401WhenAccessingMeWithoutBearerToken() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    void shouldReturn403WhenAccessingMeWithUnverifiedEmailToken() throws Exception {
        FirebaseToken token = mock(FirebaseToken.class);
        when(token.getUid()).thenReturn("uid-1");
        when(token.getEmail()).thenReturn("unverified@example.com");
        when(token.getName()).thenReturn("Guest");
        when(token.isEmailVerified()).thenReturn(false);
        when(firebaseAuth.orElseThrow().verifyIdToken("unverified-tok")).thenReturn(token);

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer unverified-tok"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("EMAIL_NOT_VERIFIED"));
    }

    @Test
    void shouldReturn200WhenAccessingMeWithVerifiedBearerToken() throws Exception {
        FirebaseToken token = mock(FirebaseToken.class);
        when(token.getUid()).thenReturn("uid-2");
        when(token.getEmail()).thenReturn("verified@example.com");
        when(token.getName()).thenReturn("Ankit");
        when(token.isEmailVerified()).thenReturn(true);
        when(firebaseAuth.orElseThrow().verifyIdToken("verified-tok")).thenReturn(token);

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer verified-tok"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uid").value("uid-2"))
                .andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    void shouldReturn400WhenSignupPayloadInvalid() throws Exception {
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"A\",\"email\":\"not-an-email\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));
    }
}
