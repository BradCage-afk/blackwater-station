package com.blackwater.web;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Clock;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Limits how fast one address can play or start games. Counts restart every minute. */
@Component
class RateLimitFilter extends OncePerRequestFilter {
    private static final Set<String> NEW_GAME = Set.of("/play", "/tutorial", "/api/games");

    private final Map<String, Integer> counts = new HashMap<>();
    private final Clock clock;
    private final int requests;
    private final int newGames;
    private long minute;

    RateLimitFilter(Clock clock, @Value("${blackwater.limits.requests-per-minute}") int requests,
                    @Value("${blackwater.limits.new-games-per-minute}") int newGames) {
        this.clock = clock;
        this.requests = requests;
        this.newGames = newGames;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().equals("/healthz");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI().replaceAll("/+$", "");
        boolean creates = request.getMethod().equals("POST") && NEW_GAME.contains(path);
        if (allowed(request.getRemoteAddr(), creates)) {
            chain.doFilter(request, response);
        } else {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setContentType("text/plain;charset=UTF-8");
            response.getWriter().write("Too many requests. Wait a minute, then try again.");
        }
    }

    private synchronized boolean allowed(String address, boolean creates) {
        long now = clock.millis() / 60_000;
        if (now != minute) {
            counts.clear();
            minute = now;
        }
        if (counts.merge(address, 1, Integer::sum) > requests) return false;
        return !creates || counts.merge("new " + address, 1, Integer::sum) <= newGames;
    }
}
