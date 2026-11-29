package in.vayumitra.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.List;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CacheConfig {

    public static final String GEOCODE_CACHE = "geocodeCache";
    public static final String AQI_CACHE = "aqiCache";
    public static final String PLAN_CACHE = "planCache";
    public static final String TTS_CACHE = "ttsCache";

    @Bean
    public CacheManager cacheManager(VayuMitraProperties properties) {
        int telemetryTtl = Math.max(1, properties.telemetry().cacheTtlMinutes());
        int planTtl = Math.max(1, properties.ai().planCacheTtlMinutes());

        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                buildCache(GEOCODE_CACHE, 500, Duration.ofMinutes(telemetryTtl)),
                buildCache(AQI_CACHE, 500, Duration.ofMinutes(telemetryTtl)),
                buildCache(PLAN_CACHE, 200, Duration.ofMinutes(planTtl)),
                buildCache(TTS_CACHE, 300, Duration.ofMinutes(30))));
        return manager;
    }

    private CaffeineCache buildCache(String name, int maxSize, Duration ttl) {
        return new CaffeineCache(
                name,
                Caffeine.newBuilder()
                        .maximumSize(maxSize)
                        .expireAfterWrite(ttl)
                        .build());
    }
}
