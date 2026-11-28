package com.blackwater.account;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.net.URI;
import org.springframework.web.filter.OncePerRequestFilter;

/** Refuses form posts sent from other websites, which is what CSRF tokens would otherwise stop. */
class SameOriginFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!request.getMethod().equals("GET") && !request.getMethod().equals("HEAD") && !sameSite(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Cross-site request refused.");
            return;
        }
        chain.doFilter(request, response);
    }

    private static boolean sameSite(HttpServletRequest request) {
        String fetch = request.getHeader("Sec-Fetch-Site");
        if (fetch != null && (fetch.equals("cross-site") || fetch.equals("same-site"))) return false;
        String origin = request.getHeader("Origin");
        if (origin == null || origin.equals("null")) return fetch == null || !fetch.equals("cross-site");
        try {
            return request.getServerName().equalsIgnoreCase(URI.create(origin).getHost());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
