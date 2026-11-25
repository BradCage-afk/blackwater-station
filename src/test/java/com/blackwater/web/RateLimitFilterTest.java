package com.blackwater.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;

class RateLimitFilterTest {
    private Instant now = Instant.EPOCH;
    private final Clock clock = new Clock() {
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    };
    private final RateLimitFilter filter = new RateLimitFilter(clock, 5, 2);

    private int send(String method, String path, String address) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr(address);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }

    @Test
    void limitsEachAddressAndRecoversNextMinute() throws Exception {
        assertThat(send("POST", "/play", "a")).isEqualTo(200);
        assertThat(send("POST", "/tutorial/", "a")).isEqualTo(200);
        assertThat(send("POST", "/api/games", "a")).isEqualTo(429);
        assertThat(send("GET", "/play/x", "a")).isEqualTo(200);
        assertThat(send("GET", "/play/x", "a")).isEqualTo(200);
        assertThat(send("GET", "/play/x", "a")).isEqualTo(429);
        assertThat(send("GET", "/healthz", "a")).isEqualTo(200);
        assertThat(send("POST", "/play", "b")).isEqualTo(200);
        now = now.plusSeconds(60);
        assertThat(send("POST", "/play", "a")).isEqualTo(200);
    }
}
