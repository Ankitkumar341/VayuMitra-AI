package in.vayumitra.auth;

import in.vayumitra.config.VayuMitraProperties;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final VayuMitraProperties properties;

    public AuthController(AuthService authService) {
        this(authService, null);
    }

    @Autowired
    public AuthController(AuthService authService, VayuMitraProperties properties) {
        this.authService = authService;
        this.properties = properties;
    }

    @GetMapping("/firebase-config")
    public Map<String, String> firebaseConfig() {
        String apiKey = properties != null && properties.firebase() != null && properties.firebase().webApiKey() != null
                ? properties.firebase().webApiKey().trim()
                : "";
        String projectId = properties != null && properties.firebase() != null && properties.firebase().projectId() != null
                ? properties.firebase().projectId().trim()
                : "";
        String authDomain = projectId.isEmpty() ? "" : projectId + ".firebaseapp.com";
        return Map.of("apiKey", apiKey, "projectId", projectId, "authDomain", authDomain);
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthDtos.AuthResponse> signup(@Valid @RequestBody AuthDtos.SignupRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.signup(request));
    }

    @PostMapping("/login")
    public AuthDtos.AuthResponse login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/resend-verification")
    public AuthDtos.AuthResponse resendVerification(
            @Valid @RequestBody AuthDtos.ResendVerificationRequest request) {
        return authService.resendVerification(request);
    }

    @PostMapping("/verification-status")
    public AuthDtos.VerificationStatusResponse verificationStatus(
            @Valid @RequestBody AuthDtos.VerificationStatusRequest request) {
        return authService.checkVerificationStatus(request);
    }

    @GetMapping("/me")
    public AuthenticatedUser currentUser(@AuthenticationPrincipal AuthenticatedUser user) {
        if (user == null || !user.emailVerified()) {
            throw new AuthException(
                    HttpStatus.FORBIDDEN,
                    "EMAIL_NOT_VERIFIED",
                    "Email verification is required to access account features.");
        }
        return user;
    }
}
