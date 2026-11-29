package in.vayumitra.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecurityHeadersFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", "geolocation=(self), microphone=(), camera=()");
        response.setHeader(
                "Content-Security-Policy",
                "default-src 'self'; "
                        + "script-src 'self' https://apis.google.com https://www.gstatic.com; "
                        + "style-src 'self' 'unsafe-inline'; "
                        + "img-src 'self' data: https://*.tile.openstreetmap.org https://lh3.googleusercontent.com; "
                        + "media-src 'self' blob:; "
                        + "connect-src 'self' https://identitytoolkit.googleapis.com https://securetoken.googleapis.com https://*.googleapis.com https://*.firebaseapp.com; "
                        + "frame-src https://*.firebaseapp.com https://accounts.google.com; "
                        + "frame-ancestors 'none';");
        filterChain.doFilter(request, response);
    }
}
