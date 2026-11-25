package com.blackwater;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApplicationTest {
    @Autowired TestRestTemplate http;

    @Test
    void servesLandingPageAndTokens() {
        assertThat(http.getForObject("/", String.class)).contains("Blackwater Station");
        assertThat(http.getForObject("/css/tokens.css", String.class)).contains("--color-bg");
    }
}
