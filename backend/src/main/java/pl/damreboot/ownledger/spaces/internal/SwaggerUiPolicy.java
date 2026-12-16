package pl.damreboot.ownledger.spaces.internal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gives Swagger UI the looser policy it needs ({@link SecurityHeaders#SWAGGER_UI_POLICY}); the header writer that runs
 * after it leaves a policy already set alone.
 */
final class SwaggerUiPolicy extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(request.getContextPath() + "/swagger-ui");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("Content-Security-Policy", SecurityHeaders.SWAGGER_UI_POLICY);
        chain.doFilter(request, response);
    }
}
