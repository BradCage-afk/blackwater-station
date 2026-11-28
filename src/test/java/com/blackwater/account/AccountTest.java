package com.blackwater.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class AccountTest {
    @Autowired MockMvc mvc;
    @Autowired PlayerStore store;

    final class Browser {
        Cookie[] cookies = {};

        MockHttpServletResponse go(MockHttpServletRequestBuilder request) throws Exception {
            if (cookies.length > 0) request.cookie(cookies);
            MockHttpServletResponse r = mvc.perform(request).andReturn().getResponse();
            if (r.getCookies().length > 0) cookies = r.getCookies();
            return r;
        }

        String page(String path) throws Exception {
            return go(get(path)).getContentAsString();
        }

        /** Clears 1-1 with the AI's help (one star). */
        void clearFirstLevel() throws Exception {
            String url = go(post("/campaign/1-1")).getHeader("Location");
            String page = page(url);
            for (int i = 0; i < 40 && page.contains(">AI step<"); i++) page = go(post(url + "/agent")).getContentAsString();
            assertThat(page).contains("Station cleared");
            page(url);
        }
    }

    private static String unique(String base) {
        return base + Long.toString(System.nanoTime() % 100_000_000L, 36);
    }

    @Test
    void signUpKeepsGuestProgressAndSignsInAgainLater() throws Exception {
        Browser b = new Browser();
        b.clearFirstLevel();
        String nick = unique("pilot");
        MockHttpServletResponse r = b.go(post("/signup").param("nickname", nick).param("password", "correct horse"));
        assertThat(r.getStatus()).isEqualTo(303);
        assertThat(b.page("/campaign")).contains(nick, "<strong>1</strong> / 90 stars");
        assertThat(b.page("/profile")).contains(nick, "Cadet", "1 / 30", "1-1");
        long id = store.byNickname(nick).orElseThrow().player().id();
        assertThat(store.progress(id).stars()).isEqualTo(1);

        b.go(post("/logout"));
        assertThat(b.page("/campaign")).contains("Sign in", "<strong>0</strong> / 90 stars");
        assertThat(b.go(post("/login").param("nickname", nick.toUpperCase()).param("password", "wrong password")).getHeader("Location")).endsWith("/login?error");
        assertThat(b.page("/login?error")).contains("do not match");
        assertThat(b.go(post("/login").param("nickname", nick.toUpperCase()).param("password", "correct horse")).getHeader("Location")).endsWith("/campaign");
        assertThat(b.page("/campaign")).contains("<strong>1</strong> / 90 stars");
        assertThat(store.progress(id).stars()).isEqualTo(1);
    }

    @Test
    void signedInRunsAreStoredInTheDatabase() throws Exception {
        Browser b = new Browser();
        String nick = unique("diver");
        b.go(post("/signup").param("nickname", nick).param("password", "longenough"));
        b.clearFirstLevel();
        long id = store.byNickname(nick).orElseThrow().player().id();
        assertThat(store.progress(id).all()).containsKey("1-1");
        assertThat(b.go(post("/campaign/1-2")).getStatus()).isEqualTo(303);
    }

    @Test
    void signUpRejectsBadNicknamesWeakPasswordsAndDuplicates() throws Exception {
        Browser b = new Browser();
        assertThat(b.go(post("/signup").param("nickname", "ab").param("password", "longenough")).getContentAsString()).contains("3 to 16");
        assertThat(b.go(post("/signup").param("nickname", "sh1thead").param("password", "longenough")).getContentAsString()).contains("different nickname");
        assertThat(b.go(post("/signup").param("nickname", unique("ok")).param("password", "short")).getContentAsString()).contains("8 to 72");
        String nick = unique("taken");
        new Browser().go(post("/signup").param("nickname", nick).param("password", "longenough"));
        MockHttpServletResponse r = b.go(post("/signup").param("nickname", nick.toUpperCase()).param("password", "longenough"));
        assertThat(r.getStatus()).isEqualTo(400);
        assertThat(r.getContentAsString()).contains("taken");
    }

    @Test
    void firstGoogleSignInAsksForANicknameThenRemembersIt() throws Exception {
        String sub = unique("google-");
        var google = oidcLogin().idToken(t -> t.subject(sub)).userInfoToken(u -> u.subject(sub));
        assertThat(mvc.perform(get("/campaign").with(google)).andReturn().getResponse().getRedirectedUrl()).isEqualTo("/nickname");
        assertThat(mvc.perform(get("/nickname").with(google)).andReturn().getResponse().getContentAsString()).contains("Pick a nickname");
        String nick = unique("g_");
        assertThat(mvc.perform(post("/nickname").param("nickname", nick).with(google)).andReturn().getResponse().getStatus()).isEqualTo(303);
        assertThat(store.byGoogle(sub)).isPresent();
        assertThat(mvc.perform(get("/campaign").with(google)).andReturn().getResponse().getContentAsString()).contains(nick);
    }

    @Test
    void deletingAnAccountRemovesItsProgress() throws Exception {
        Browser b = new Browser();
        String nick = unique("gone");
        b.go(post("/signup").param("nickname", nick).param("password", "longenough"));
        b.clearFirstLevel();
        assertThat(b.go(post("/account/delete")).getHeader("Location")).isEqualTo("/profile");
        assertThat(b.go(post("/account/delete").param("confirm", "yes")).getHeader("Location")).isEqualTo("/");
        assertThat(store.byNickname(nick)).isEmpty();
        assertThat(b.page("/campaign")).contains("Sign in");
    }

    @Test
    void postsFromOtherSitesAreRefused() throws Exception {
        assertThat(mvc.perform(post("/play").header("Origin", "https://evil.example")).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(post("/play").header("Sec-Fetch-Site", "cross-site")).andReturn().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.perform(post("/play").header("Origin", "http://localhost")).andReturn().getResponse().getStatus()).isEqualTo(303);
    }

    @Test
    void nicknameRules() {
        assertThat(Nicknames.problem("Anshuman")).isEmpty();
        assertThat(Nicknames.problem("a_b_9")).isEmpty();
        assertThat(Nicknames.problem("no spaces")).isPresent();
        assertThat(Nicknames.problem("waytoolongnickname1")).isPresent();
        assertThat(Nicknames.problem("Adm1n_x")).isPresent();
    }
}
