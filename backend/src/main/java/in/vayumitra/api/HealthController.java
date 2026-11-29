package in.vayumitra.api;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class HealthController {

    private static final Path VISITOR_FILE =
            Path.of(System.getProperty("java.io.tmpdir"), "vayumitra-visitors.txt");

    private final AtomicLong visitorCounter = new AtomicLong(loadInitialCount());

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of(
                "status", "UP",
                "service", "vayumitra",
                "timestamp", Instant.now().toString());
    }

    @PostMapping("/visitors/hit")
    public Map<String, Long> recordVisit() {
        long next = visitorCounter.incrementAndGet();
        persistCount(next);
        return Map.of("totalVisitors", next);
    }

    @GetMapping("/visitors")
    public Map<String, Long> getVisitors() {
        return Map.of("totalVisitors", visitorCounter.get());
    }

    private long loadInitialCount() {
        try {
            if (Files.exists(VISITOR_FILE)) {
                String raw = Files.readString(VISITOR_FILE).trim();
                if (!raw.isEmpty()) {
                    return Math.max(0L, Long.parseLong(raw));
                }
            }
        } catch (IOException | NumberFormatException ignored) {
            // Start cleanly from 0 if the counter file is unreadable.
        }
        return 0L;
    }

    private void persistCount(long value) {
        try {
            Files.writeString(VISITOR_FILE, Long.toString(value));
        } catch (IOException ignored) {
            // Non-fatal if temp storage is read-only.
        }
    }
}
