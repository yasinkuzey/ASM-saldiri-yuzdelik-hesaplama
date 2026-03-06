package com.asm.security;

import com.asm.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.MessageDigest;
import java.time.OffsetDateTime;

@Component
@Order(1)
public class InternalTokenFilter implements Filter {

    @Value("${app.internal-api-token}")
    private String internalToken;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String path = request.getRequestURI();

        if (path.startsWith("/internal/")) {
            String token = request.getHeader("X-Internal-Token");
            
            // Security: Constant-time comparison to prevent timing attacks
            boolean authorized = token != null && MessageDigest.isEqual(
                    token.getBytes(), 
                    internalToken.getBytes()
            );

            if (!authorized) {
                ErrorResponse error = ErrorResponse.builder()
                        .status(HttpServletResponse.SC_UNAUTHORIZED)
                        .message("Unauthorized - Invalid internal token")
                        .timestamp(OffsetDateTime.now())
                        .build();
                
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                response.getWriter().write(objectMapper.writeValueAsString(error));
                return;
            }
        }

        chain.doFilter(req, res);
    }
}
