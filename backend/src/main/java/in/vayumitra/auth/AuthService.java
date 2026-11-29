package in.vayumitra.auth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.google.firebase.auth.AuthErrorCode;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import com.google.firebase.auth.UserRecord;
import in.vayumitra.config.VayuMitraProperties;
import in.vayumitra.user.UserProfileEntity;
import in.vayumitra.user.UserProfileRepository;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class AuthService {

    private static final String IDENTITY_TOOLKIT_BASE =
            "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword";
    private static final String IDENTITY_TOOLKIT_ROOT =
            "https://identitytoolkit.googleapis.com/v1/accounts";

    private final Optional<FirebaseAuth> firebaseAuth;
    private final Optional<UserProfileRepository> userProfileRepository;
    private final RestClient restClient;
    private final VayuMitraProperties properties;
    private final String signInUrl;

    @org.springframework.beans.factory.annotation.Autowired
    public AuthService(
            Optional<FirebaseAuth> firebaseAuth,
            Optional<UserProfileRepository> userProfileRepository,
            @Qualifier("telemetryRestClient") RestClient restClient,
            VayuMitraProperties properties) {
        this(firebaseAuth, userProfileRepository, restClient, properties, IDENTITY_TOOLKIT_BASE);
    }

    AuthService(
            Optional<FirebaseAuth> firebaseAuth,
            RestClient restClient,
            VayuMitraProperties properties,
            String signInUrl) {
        this(firebaseAuth, Optional.empty(), restClient, properties, signInUrl);
    }

    AuthService(
            Optional<FirebaseAuth> firebaseAuth,
            Optional<UserProfileRepository> userProfileRepository,
            RestClient restClient,
            VayuMitraProperties properties,
            String signInUrl) {
        this.firebaseAuth = firebaseAuth;
        this.userProfileRepository = userProfileRepository;
        this.restClient = restClient;
        this.properties = properties;
        this.signInUrl = signInUrl;
    }

    public AuthDtos.AuthResponse signup(AuthDtos.SignupRequest request) {
        String cleanName = request.name().trim();
        String cleanEmail = request.email().trim().toLowerCase();
        if (firebaseAuth.isPresent()) {
            FirebaseAuth auth = firebaseAuth.get();
            try {
                UserRecord.CreateRequest createReq = new UserRecord.CreateRequest()
                        .setDisplayName(cleanName)
                        .setEmail(cleanEmail)
                        .setPassword(request.password())
                        .setEmailVerified(false);
                UserRecord created = auth.createUser(createReq);
                syncUserProfile(created.getUid(), created.getEmail(), created.getDisplayName(), false);

                String verificationLink = generateVerificationLinkSafely(auth, created.getEmail());
                return new AuthDtos.AuthResponse(
                        created.getUid(),
                        created.getEmail(),
                        created.getDisplayName(),
                        false,
                        null,
                        verificationLink,
                        "Account created. Please verify your email address before logging in.");
            } catch (FirebaseAuthException ex) {
                if (ex.getAuthErrorCode() == AuthErrorCode.EMAIL_ALREADY_EXISTS) {
                    throw new AuthException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "An account with this email already exists.");
                }
                throw new AuthException(HttpStatus.BAD_REQUEST, "SIGNUP_FAILED", ex.getMessage());
            }
        }
        return signupViaIdentityToolkit(cleanName, cleanEmail, request.password());
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        String idToken = request.idToken();
        if (idToken == null || idToken.isBlank()) {
            if (request.email() == null || request.email().isBlank()
                    || request.password() == null || request.password().isBlank()) {
                throw new AuthException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_INPUT",
                        "Provide either a Firebase idToken or email and password.");
            }
            idToken = signInWithEmailPassword(request.email().trim(), request.password());
        }

        AuthenticatedUser user = verifyIdToken(idToken);
        if (!user.emailVerified()) {
            throw new AuthException(
                    HttpStatus.FORBIDDEN,
                    "EMAIL_NOT_VERIFIED",
                    "Your email is not verified yet. Please check your inbox and verify before logging in.");
        }
        syncUserProfile(user.uid(), user.email(), user.name(), true);
        return new AuthDtos.AuthResponse(
                user.uid(),
                user.email(),
                user.name(),
                true,
                idToken,
                null,
                "Login successful.");
    }

    public AuthenticatedUser verifyIdToken(String idToken) {
        if (firebaseAuth.isPresent()) {
            try {
                FirebaseToken decoded = firebaseAuth.get().verifyIdToken(idToken);
                return new AuthenticatedUser(
                        decoded.getUid(),
                        decoded.getEmail() != null ? decoded.getEmail() : "",
                        decoded.getName() != null ? decoded.getName() : "",
                        decoded.isEmailVerified());
            } catch (FirebaseAuthException ex) {
                throw new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Invalid or expired Firebase token.");
            }
        }
        return lookupUserByIdToken(idToken);
    }

    public AuthDtos.VerificationStatusResponse checkVerificationStatus(AuthDtos.VerificationStatusRequest request) {
        String email = request.email().trim().toLowerCase();
        if (firebaseAuth.isPresent()) {
            try {
                UserRecord user = firebaseAuth.get().getUserByEmail(email);
                boolean verified = user.isEmailVerified();
                return new AuthDtos.VerificationStatusResponse(
                        email,
                        verified,
                        verified ? "Email verified successfully!" : "Waiting for email verification...");
            } catch (FirebaseAuthException ex) {
                throw new AuthException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "No account found for that email.");
            }
        }
        if (request.password() == null || request.password().isBlank()) {
            return new AuthDtos.VerificationStatusResponse(
                    email, false, "Waiting for email verification...");
        }
        String idToken = signInWithEmailPassword(email, request.password());
        AuthenticatedUser user = lookupUserByIdToken(idToken);
        return new AuthDtos.VerificationStatusResponse(
                email,
                user.emailVerified(),
                user.emailVerified() ? "Email verified successfully!" : "Waiting for email verification...");
    }

    public AuthDtos.AuthResponse resendVerification(AuthDtos.ResendVerificationRequest request) {
        FirebaseAuth auth = requireFirebaseAuth();
        String email = request.email().trim().toLowerCase();
        try {
            UserRecord user = auth.getUserByEmail(email);
            if (user.isEmailVerified()) {
                return new AuthDtos.AuthResponse(
                        user.getUid(), user.getEmail(), user.getDisplayName(), true,
                        null, null, "Email is already verified.");
            }
            String link = auth.generateEmailVerificationLink(email);
            return new AuthDtos.AuthResponse(
                    user.getUid(), user.getEmail(), user.getDisplayName(), false,
                    null, link, "Verification link generated.");
        } catch (FirebaseAuthException ex) {
            throw new AuthException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "No account found for that email.");
        }
    }

    private void syncUserProfile(String uid, String email, String fullName, boolean emailVerified) {
        userProfileRepository.ifPresent(repo -> {
            UserProfileEntity entity = repo.findById(uid)
                    .orElseGet(() -> new UserProfileEntity(uid, email, fullName, null, emailVerified));
            entity.setEmail(email);
            if (fullName != null && !fullName.isBlank()) {
                entity.setFullName(fullName);
            }
            entity.setEmailVerified(emailVerified);
            repo.save(entity);
        });
    }

    private AuthDtos.AuthResponse signupViaIdentityToolkit(String name, String email, String password) {
        String webApiKey = requireWebApiKey();
        try {
            IdentityToolkitResponse created = restClient.post()
                    .uri(IDENTITY_TOOLKIT_ROOT + ":signUp?key=" + webApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("email", email, "password", password, "returnSecureToken", true))
                    .retrieve()
                    .body(IdentityToolkitResponse.class);
            if (created == null || created.idToken() == null || created.localId() == null) {
                throw new AuthException(HttpStatus.BAD_REQUEST, "SIGNUP_FAILED", "Unable to create Firebase account.");
            }

            restClient.post()
                    .uri(IDENTITY_TOOLKIT_ROOT + ":update?key=" + webApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("idToken", created.idToken(), "displayName", name, "returnSecureToken", false))
                    .retrieve()
                    .toBodilessEntity();

            restClient.post()
                    .uri(IDENTITY_TOOLKIT_ROOT + ":sendOobCode?key=" + webApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("requestType", "VERIFY_EMAIL", "idToken", created.idToken()))
                    .retrieve()
                    .toBodilessEntity();

            syncUserProfile(created.localId(), email, name, false);
            return new AuthDtos.AuthResponse(
                    created.localId(),
                    email,
                    name,
                    false,
                    null,
                    null,
                    "Verification email sent to " + email + ". Please check your inbox and verify before logging in.");
        } catch (RestClientException ex) {
            String msg = ex.getMessage() != null && ex.getMessage().contains("EMAIL_EXISTS")
                    ? "An account with this email already exists."
                    : "Unable to create account with Firebase.";
            HttpStatus status = msg.contains("already exists") ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
            String code = msg.contains("already exists") ? "EMAIL_EXISTS" : "SIGNUP_FAILED";
            throw new AuthException(status, code, msg);
        }
    }

    private AuthenticatedUser lookupUserByIdToken(String idToken) {
        String webApiKey = requireWebApiKey();
        try {
            LookupResponse resp = restClient.post()
                    .uri(IDENTITY_TOOLKIT_ROOT + ":lookup?key=" + webApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("idToken", idToken))
                    .retrieve()
                    .body(LookupResponse.class);
            if (resp == null || resp.users() == null || resp.users().isEmpty()) {
                throw new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Invalid or expired Firebase token.");
            }
            LookupUser u = resp.users().get(0);
            return new AuthenticatedUser(
                    u.localId(),
                    u.email() != null ? u.email() : "",
                    u.displayName() != null ? u.displayName() : "",
                    Boolean.TRUE.equals(u.emailVerified()));
        } catch (RestClientException ex) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "Invalid or expired Firebase token.");
        }
    }

    private String requireWebApiKey() {
        String webApiKey = properties.firebase() != null ? properties.firebase().webApiKey() : "";
        if (webApiKey == null || webApiKey.isBlank()) {
            throw new AuthException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "FIREBASE_WEB_KEY_MISSING",
                    "FIREBASE_WEB_API_KEY is not configured on the server.");
        }
        return webApiKey;
    }

    private String signInWithEmailPassword(String email, String password) {
        String webApiKey = requireWebApiKey();
        try {
            IdentityToolkitResponse resp = restClient.post()
                    .uri(signInUrl + "?key=" + webApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("email", email, "password", password, "returnSecureToken", true))
                    .retrieve()
                    .body(IdentityToolkitResponse.class);
            if (resp == null || resp.idToken() == null || resp.idToken().isBlank()) {
                throw new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password.");
            }
            return resp.idToken();
        } catch (RestClientException ex) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password.");
        }
    }

    private String generateVerificationLinkSafely(FirebaseAuth auth, String email) {
        try {
            return auth.generateEmailVerificationLink(email);
        } catch (FirebaseAuthException ex) {
            return null;
        }
    }

    private FirebaseAuth requireFirebaseAuth() {
        return firebaseAuth.orElseThrow(() -> new AuthException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "FIREBASE_NOT_CONFIGURED",
                "Firebase credentials are not configured yet on the server."));
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record IdentityToolkitResponse(String idToken, String email, String localId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LookupResponse(java.util.List<LookupUser> users) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record LookupUser(String localId, String email, String displayName, Boolean emailVerified) {}
}
