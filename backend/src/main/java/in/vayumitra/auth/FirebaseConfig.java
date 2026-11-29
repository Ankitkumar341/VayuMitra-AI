package in.vayumitra.auth;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import in.vayumitra.config.VayuMitraProperties;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FirebaseConfig {

    private static final Logger log = LoggerFactory.getLogger(FirebaseConfig.class);

    @Bean
    public FirebaseAuth firebaseAuth(VayuMitraProperties properties) {
        VayuMitraProperties.Firebase fb = properties.firebase();
        if (fb == null) {
            return null;
        }
        try {
            if (!FirebaseApp.getApps().isEmpty()) {
                return FirebaseAuth.getInstance();
            }

            GoogleCredentials credentials = resolveCredentials(fb);
            if (credentials == null) {
                log.info("Firebase Admin credentials not configured; running in guest-only mode until set.");
                return null;
            }

            FirebaseOptions.Builder builder = FirebaseOptions.builder().setCredentials(credentials);
            if (fb.projectId() != null && !fb.projectId().isBlank()) {
                builder.setProjectId(fb.projectId().trim());
            }
            FirebaseApp app = FirebaseApp.initializeApp(builder.build());
            log.info("Firebase Admin SDK initialized for project {}", app.getOptions().getProjectId());
            return FirebaseAuth.getInstance(app);
        } catch (IOException ex) {
            log.warn("Failed to initialize Firebase Admin SDK: {}", ex.getMessage());
            return null;
        }
    }

    private GoogleCredentials resolveCredentials(VayuMitraProperties.Firebase fb) throws IOException {
        if (fb.serviceAccountJson() != null && !fb.serviceAccountJson().isBlank()) {
            try (InputStream in = new ByteArrayInputStream(
                    fb.serviceAccountJson().trim().getBytes(StandardCharsets.UTF_8))) {
                return GoogleCredentials.fromStream(in);
            }
        }
        if (fb.serviceAccountPath() != null && !fb.serviceAccountPath().isBlank()) {
            try (InputStream in = new FileInputStream(fb.serviceAccountPath().trim())) {
                return GoogleCredentials.fromStream(in);
            }
        }
        return null;
    }
}
