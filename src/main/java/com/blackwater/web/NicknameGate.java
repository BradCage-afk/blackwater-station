package com.blackwater.web;

import com.blackwater.account.Accounts;
import jakarta.servlet.http.*;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;

/** Sends a first-time Google player to pick a nickname before anything else. */
@Configuration
class NicknameGate implements WebMvcConfigurer {
    private final Accounts accounts;

    NicknameGate(Accounts accounts) {
        this.accounts = accounts;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
                if (request.getMethod().equals("GET") && accounts.needsNickname()) {
                    response.sendRedirect("/nickname");
                    return false;
                }
                return true;
            }
        }).addPathPatterns("/", "/campaign", "/profile", "/play/**");
    }
}
