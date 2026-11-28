package com.blackwater.account;

import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

/**
 * Everything stays playable without signing in. Forms are protected from other sites by SameSite
 * cookies plus {@link SameOriginFilter}, so Spring's CSRF tokens are not used.
 * Google sign-in switches on when GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET are set.
 */
@Configuration
class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty("google.client-id")
    ClientRegistrationRepository google(@Value("${google.client-id}") String id, @Value("${google.client-secret}") String secret) {
        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(id).clientSecret(secret).scope("openid").build());
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, Accounts accounts,
                                 org.springframework.beans.factory.ObjectProvider<ClientRegistrationRepository> google) throws Exception {
        AuthenticationSuccessHandler afterSignIn = (request, response, auth) -> {
            accounts.mergeGuest(request.getSession());
            response.sendRedirect(accounts.needsNickname() ? "/nickname" : "/campaign");
        };
        http.authorizeHttpRequests(a -> a.anyRequest().permitAll())
                .csrf(AbstractHttpConfigurer::disable)
                .headers(h -> h.cacheControl(c -> c.disable()))
                .formLogin(f -> f.loginPage("/login").loginProcessingUrl("/login").usernameParameter("nickname")
                        .successHandler(afterSignIn).failureUrl("/login?error"))
                .logout(l -> l.logoutUrl("/logout").logoutSuccessUrl("/"))
                .addFilterBefore(new SameOriginFilter(), org.springframework.security.web.csrf.CsrfFilter.class);
        if (google.getIfAvailable() != null) {
            http.oauth2Login(o -> o.loginPage("/login").successHandler(afterSignIn).failureUrl("/login?error"));
        }
        return http.build();
    }
}
