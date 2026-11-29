package in.vayumitra;

import in.vayumitra.config.VayuMitraProperties;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
@EnableConfigurationProperties(VayuMitraProperties.class)
public class VayuMitraApplication {

    private static final Logger log = LoggerFactory.getLogger(VayuMitraApplication.class);

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(VayuMitraApplication.class);
        String datasourceUrl = System.getenv("SPRING_DATASOURCE_URL");
        if (datasourceUrl == null || datasourceUrl.isBlank()) {
            log.info("SPRING_DATASOURCE_URL not set; running without JPA persistence until Supabase JDBC is configured.");
            app.setDefaultProperties(Map.of(
                    "spring.autoconfigure.exclude",
                    "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                            + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
                            + "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration"));
        }
        app.run(args);
    }
}
