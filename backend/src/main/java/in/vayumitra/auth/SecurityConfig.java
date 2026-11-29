package in.vayumitra.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import in.vayumitra.api.dto.ApiError;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AuthService authService,
            ObjectMapper objectMapper) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/me", "/api/user/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authEx) -> {
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            ApiError err = new ApiError(
                                    "UNAUTHORIZED",
                                    "Authentication required. Please sign in with a verified email.",
                                    Instant.now().toString(),
                                    request.getRequestURI(),
                                    null);
                            objectMapper.writeValue(response.getWriter(), err);
                        })
                        .accessDeniedHandler((request, response, deniedEx) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            ApiError err = new ApiError(
                                    "FORBIDDEN",
                                    "Access denied.",
                                    Instant.now().toString(),
                                    request.getRequestURI(),
                                    null);
                            objectMapper.writeValue(response.getWriter(), err);
                        }))
                .addFilterBefore(new FirebaseTokenFilter(authService), UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
