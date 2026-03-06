package com.asm.security;

import com.asm.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@Order(0) // Run before other filters
public class RateLimitFilter implements Filter {

    private final Map<String, RateLimitInfo> limiters = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    // 100 requests per minute per IP (Simple demo logic)
    private static final int MAX_REQUESTS = 100;
    private static final long TIME_WINDOW_MS = 60_000;

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) 
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String ip = request.getRemoteAddr();
        RateLimitInfo info = limiters.computeIfAbsent(ip, k -> new RateLimitInfo());

        synchronized (info) {
            long now = System.currentTimeMillis();
            if (now - info.lastResetTime > TIME_WINDOW_MS) {
                info.count.set(0);
                info.lastResetTime = now;
            }

            if (info.count.incrementAndGet() > MAX_REQUESTS) {
                ErrorResponse error = ErrorResponse.builder()
                        .status(HttpStatus.TOO_MANY_REQUESTS.value())
                        .message("Too many requests. Please try again later.")
                        .timestamp(OffsetDateTime.now())
                        .build();

                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setContentType("application/json");
                response.getWriter().write(objectMapper.writeValueAsString(error));
                return;
            }
        }

        chain.doFilter(req, res);
    }

    private static class RateLimitInfo {
        AtomicInteger count = new AtomicInteger(0);
        long lastResetTime = System.currentTimeMillis();
    }
}
