package com.loop.dfs.rdas.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Guards every path under {@code /api/v1/admin/**} with a static API key carried
 * in the {@code X-Admin-Api-Key} request header.
 *
 * <p>For non-admin paths the filter is a no-op. On admin paths a missing or
 * wrong key results in a 401 application/problem+json response; the request
 * never reaches the controller.
 *
 * <p>The key is injected from {@code rdas.admin.api-key} and should be
 * delivered to the pod via a Kubernetes Secret (never baked into the image).
 */
@Slf4j
@Component
public class AdminApiKeyFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Admin-Api-Key";
    private static final String ADMIN_PREFIX = "/api/v1/admin";

    @Value("${rdas.admin.api-key}")
    private String expectedKey;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if (!request.getRequestURI().startsWith(ADMIN_PREFIX)) {
            chain.doFilter(request, response);
            return;
        }

        String provided = request.getHeader(HEADER);
        if (expectedKey.equals(provided)) {
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(
                            "admin", null,
                            List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
            chain.doFilter(request, response);
        } else {
            log.warn("Admin access denied: missing or invalid {} header from {}",
                    HEADER, request.getRemoteAddr());
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.getWriter().write("""
                    {"type":"urn:rdas:problem:unauthorized","title":"Unauthorized",\
                    "status":401,"detail":"Valid X-Admin-Api-Key header is required"}""");
        }
    }
}
