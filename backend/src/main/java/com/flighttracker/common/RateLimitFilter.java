package com.flighttracker.common;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Small fixed-window rate limiter per client IP. It protects the price provider quota (search) and
 * slows down password guessing (login and registration).
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        int limit = limitFor(request.getRequestURI());
        if (limit > 0) {
            String key = request.getRemoteAddr() + "|" + (limit == AUTH_LIMIT ? "auth" : "search");
            long now = System.currentTimeMillis();
            Window window = windows.compute(key, (k, w) -> w == null || now - w.start > WINDOW_MS ? new Window(now) : w);
            if (window.count.incrementAndGet() > limit) {
                response.setStatus(429);
                response.setContentType("application/json");
                response.getWriter().write("{\"error\":\"Too many requests, try again in a minute\"}");
                return;
            }
            if (windows.size() > 10_000) {
                windows.entrySet().removeIf(e -> now - e.getValue().start > WINDOW_MS);
            }
        }
        chain.doFilter(request, response);
    }

    static final int AUTH_LIMIT = 20;
    static final int SEARCH_LIMIT = 90;

    private static int limitFor(String uri) {
        if (uri.startsWith("/api/auth/")) {
            return AUTH_LIMIT;
        }
        if (uri.startsWith("/api/flights/search")) {
            return SEARCH_LIMIT;
        }
        return 0;
    }

    private static final class Window {
        final long start;
        final AtomicInteger count = new AtomicInteger();

        Window(long start) {
            this.start = start;
        }
    }
}
