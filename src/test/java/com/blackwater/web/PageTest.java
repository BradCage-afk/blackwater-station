package com.blackwater.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import java.util.regex.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PageTest {
    @Autowired MockMvc mvc;

    private MockHttpServletResponse send(String path, String name, String value) throws Exception {
        var request = post(path);
        if (name != null) request.param(name, value);
        return mvc.perform(request).andReturn().getResponse();
    }

    private String start(String seed) throws Exception {
        MockHttpServletResponse r = mvc.perform(post("/play").param("seed", seed).param("mode", "expert")).andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(303);
        return r.getHeader("Location");
    }

    private String page(String path) throws Exception {
        MockHttpServletResponse r = mvc.perform(get(path)).andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        return r.getContentAsString();
    }

    /** The timer moves between loads; everything else must match. */
    private static String withoutClock(String page) {
        return page.replaceAll("data-elapsed=\"\\d+\"", "").replaceAll(">\\d+:\\d\\d<", "><");
    }

    private static int count(String text, String regex) {
        return (int) Pattern.compile(regex).matcher(text).results().count();
    }

    @Test
    void pagesContainNoJavaScript() throws Exception {
        for (String page : new String[]{page("/"), page(start("7"))}) {
            assertThat(page).doesNotContain("onclick", "javascript:").contains("<script src=\"/js/clock.js?v=");
        }
    }

    @Test
    void livePagesHideSeedAndHazardsThenRevealThem() throws Exception {
        String url = start("8765432109876");
        String page = page(url);
        int steps = 0;
        while (page.contains(">AI step<")) {
            assertThat(withoutClock(page(url + "?reveal=true"))).isEqualTo(withoutClock(page(url)));
            assertThat(page).doesNotContain("8765432109876");
            assertThat(count(page, "class=\"room danger")).isLessThanOrEqualTo(count(page, "class=\"crossbar\""));
            assertThat(count(page, "class=\"spot\"")).isEqualTo(16);
            assertThat(send(url + "/agent", null, null).getStatus()).isEqualTo(200);
            page = page(url);
            assertThat(page).contains("class=\"ai\"");
            assertThat(++steps).isLessThan(30);
        }
        assertThat(page).contains("8765432109876", "Retry this station");
        assertThat(count(page, "class=\"room danger")).isLessThanOrEqualTo(count(page, "class=\"crossbar\""));
        assertThat(count(page(url + "?reveal=true"), "class=\"room danger")).isEqualTo(6);
    }

    @Test
    void illegalActionsShowTheReasonOnce() throws Exception {
        String url = start("5");
        assertThat(send(url + "/move", "room", "0").getContentAsString()).contains("You are not next to the airlock.");
        assertThat(page(url)).doesNotContain("not next to").contains("<strong>18</strong>");
        assertThat(send(url + "/mark", "room", "0").getContentAsString()).contains("Only unknown rooms can be marked.");
    }

    @Test
    void marksToggleAndPingAnimatesOnce() throws Exception {
        String url = start("5");
        Matcher free = Pattern.compile("value=\"(\\d+)\"[^>]*aria-label=\"Room [A-D][1-4], unknown").matcher(page(url));
        assertThat(free.find()).isTrue();
        send(url + "/mark", "room", free.group(1));
        assertThat(count(page(url), "room suspected")).isEqualTo(1);
        send(url + "/mark", "room", free.group(1));
        assertThat(count(page(url), "room suspected")).isZero();
        assertThat(send(url + "/ping", null, null).getContentAsString()).contains("sonar-ring", "<strong>16</strong>");
        assertThat(page(url)).doesNotContain("sonar-ring");
    }

    @Test
    void normalGameHidesFloodedRoomsAndComparesWithTheAi() throws Exception {
        for (int seed = 0; seed < 15; seed++) {
            String url = send("/play", "seed", "" + seed).getHeader("Location");
            String page = page(url);
            while (page.contains(">AI step<")) {
                assertThat(count(page, "class=\"room danger")).isLessThanOrEqualTo(count(page, "It is flooded"));
                send(url + "/agent", null, null);
                page = page(url);
            }
            assertThat(page).contains("Alone, the AI");
            assertThat(count(page(url + "?reveal=true"), "class=\"room danger")).isEqualTo(6);
        }
    }

    @Test
    void humanRunIsComparedWithTheAi() throws Exception {
        String url = send("/play", "seed", "4").getHeader("Location");
        String page = page(url);
        while (page.contains(">AI step<")) {
            Matcher m = Pattern.compile("value=\"(\\d+)\"[^>]*adjacent\">").matcher(page);
            assertThat(m.find()).isTrue();
            send(url + "/move", "room", m.group(1));
            page = page(url);
        }
        assertThat(page).containsPattern("The AI (finished|did not)");
    }

    @Test
    void bothTutorialsCanBeFinishedByFollowingThem() throws Exception {
        for (var rules : com.blackwater.engine.Ruleset.values()) {
            Tutorial tutorial = Tutorial.of(rules);
            String url = send("/tutorial", "mode", rules.name().toLowerCase()).getHeader("Location");
            assertThat(send(url + "/agent", null, null).getContentAsString()).contains("AI is off");
            for (Tutorial.Step step : tutorial.steps()) {
                assertThat(send(url + "/move", "room", "9").getContentAsString()).contains("Not yet.", step.happened(), step.todo());
                send(url + "/" + step.action(), step.room() == null ? null : "room", "" + step.room());
            }
            assertThat(page(url)).contains("Tutorial complete", "Play a real station").doesNotContain("Seed ");
        }
    }

    @Test
    void scanSaysItIsOnAndExplainsWhenTooEarly() throws Exception {
        String url = send("/tutorial", null, null).getHeader("Location");
        assertThat(page(url + "?mode=scan")).contains("Not yet, that comes later.").doesNotContain("Scan is on");
        assertThat(count(page(url + "?mode=scan"), "class=\"spot\"[^>]*adjacent\">")).isEqualTo(2);
        send(url + "/move", "room", "2");
        assertThat(page(url + "?mode=scan")).contains("Scan is on. Now click room A2 on the map.", "choosing");
        assertThat(page(url)).contains("Press Scan").doesNotContain("Scan is on");
    }

    @Test
    void riskMapShowsOnlyUnknownRoomsAndCountsAsHelp() throws Exception {
        String url = send("/play", "seed", "4").getHeader("Location");
        assertThat(count(page(url), "class=\"risk\"")).isZero();
        send(url + "/risks", null, null);
        assertThat(count(page(url), "class=\"risk\"")).isEqualTo(count(page(url), "class=\"room unknown")).isEqualTo(9);
        for (int i = 0; i < 40 && page(url).contains(">AI step<"); i++) {
            Matcher m = Pattern.compile("value=\"(\\d+)\"[^>]*adjacent[^>]*\">").matcher(page(url));
            assertThat(m.find()).isTrue();
            send(url + "/move", "room", m.group(1));
        }
        assertThat(page(url)).contains("Alone, the AI").doesNotContain("class=\"risk\"");
    }

    @Test
    void autoplayPagesRefreshAndActionsPauseIt() throws Exception {
        String url = send("/play", "seed", "4").getHeader("Location");
        assertThat(page(url)).doesNotContain("http-equiv=\"refresh\"");
        send(url + "/autoplay", "speed", "slow");
        String first = page(url);
        assertThat(first).contains("content=\"4;url=" + url + "\"", "Pause", "<strong>16</strong>");
        assertThat(count(first, "class=\"spot\"[^>]* disabled")).isEqualTo(16);
        assertThat(page(url)).contains("<strong>16</strong>");
        send(url + "/autoplay", "speed", "off");
        assertThat(page(url)).doesNotContain("http-equiv=\"refresh\"").contains(">AI step<");
        String tutorial = send("/tutorial", null, null).getHeader("Location");
        assertThat(send(tutorial + "/autoplay", "speed", "fast").getContentAsString()).contains("AI is off").doesNotContain("http-equiv=\"refresh\"");
    }

    @Test
    void leavingOffersToResume() throws Exception {
        String url = start("5");
        assertThat(page(url)).contains("href=\"/?run=" + url.substring(6) + "\"");
        assertThat(page("/?run=" + url.substring(6))).contains("Resume your run", "href=\"" + url + "\"");
        assertThat(page("/?run=%22%3E%3Cb%3E")).doesNotContain("Resume your run", "<b>");
        assertThat(page("/")).doesNotContain("Resume your run");
    }

    @Test
    void actionsAnswerWithThePageAndIgnoreStaleClicks() throws Exception {
        String url = start("5");
        String first = page(url);
        Matcher turn = Pattern.compile("name=\"turn\" value=\"(\\d+)\"").matcher(first);
        assertThat(turn.find()).isTrue();
        var ping = post(url + "/ping").param("turn", turn.group(1));
        MockHttpServletResponse r = mvc.perform(ping).andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(200);
        assertThat(r.getContentAsString()).contains("<strong>16</strong>", "sonar-ring");
        r = mvc.perform(post(url + "/ping").param("turn", turn.group(1))).andReturn().getResponse();
        assertThat(r.getContentAsString()).contains("<strong>16</strong>").doesNotContain("class=\"error\"", "sonar-ring");
        assertThat(r.getContentAsString()).contains("name=\"turn\" value=\"" + (Integer.parseInt(turn.group(1)) + 1) + "\"");
        assertThat(page(url)).containsPattern("main\\.css\\?v=[0-9a-f]+");
    }

    @Test
    void styleSheetsAreCachedForAYear() throws Exception {
        MockHttpServletResponse r = mvc.perform(get("/css/main.css")).andReturn().getResponse();
        assertThat(r.getHeader("Cache-Control")).contains("max-age=31536000", "public");
        assertThat(mvc.perform(get(start("5"))).andReturn().getResponse().getHeader("Cache-Control")).contains("no-store");
    }

    @Test
    void homePageCarriesTheSignature() throws Exception {
        String home = page("/");
        assertThat(home).contains("Made by</span> <strong>Anshuman</strong>", "class=\"credit-drone\" aria-hidden=\"true\"");
        assertThat(home).contains("class=\"intro\"", "href=\"/campaign\"");
        String back = mvc.perform(get("/").header("Referer", "http://localhost/play/x")).andReturn().getResponse().getContentAsString();
        assertThat(back).contains("Anshuman").doesNotContain("class=\"intro\"");
        String away = mvc.perform(get("/").header("Referer", "https://example.com/")).andReturn().getResponse().getContentAsString();
        assertThat(away).contains("class=\"intro\"");
        assertThat(mvc.perform(get("/").header("Referer", "::nonsense")).andReturn().getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void signatureAppearsOnlyOnTheHomePage() throws Exception {
        String url = send("/play", "seed", "4").getHeader("Location");
        String page = page(url);
        for (int i = 0; i < 40 && page.contains(">AI step<"); i++) page = send(url + "/agent", null, null).getContentAsString();
        assertThat(page).contains("All cores out").doesNotContain("Anshuman", "credit-drone");
        assertThat(page(start("6"))).doesNotContain("Anshuman");
    }

    @Test
    void badSeedsAreExplainedAndEscaped() throws Exception {
        MockHttpServletResponse r = send("/play", "seed", "\"><b>x");
        assertThat(r.getStatus()).isEqualTo(400);
        assertThat(r.getContentAsString()).contains("Use a whole number").doesNotContain("<b>x");
        assertThat(send("/play", "seed", "-1").getStatus()).isEqualTo(400);
        assertThat(send("/play", "seed", "").getStatus()).isEqualTo(303);
    }

    @Test
    void missingGamesShowTheHomePage() throws Exception {
        MockHttpServletResponse r = mvc.perform(get("/play/nope")).andReturn().getResponse();
        assertThat(r.getStatus()).isEqualTo(404);
        assertThat(r.getContentAsString()).contains("expired");
        assertThat(send("/play/nope/ping", null, null).getStatus()).isEqualTo(404);
    }

    /** A tiny browser: keeps the session cookie between requests. */
    final class Browser {
        jakarta.servlet.http.Cookie[] cookies = {};

        MockHttpServletResponse go(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request) throws Exception {
            if (cookies.length > 0) request.cookie(cookies);
            MockHttpServletResponse r = mvc.perform(request).andReturn().getResponse();
            if (r.getCookies().length > 0) cookies = r.getCookies();
            return r;
        }

        String page(String path) throws Exception {
            return go(get(path)).getContentAsString();
        }
    }

    @Test
    void campaignLocksLevelsAndRecordsClearedOnes() throws Exception {
        Browser b = new Browser();
        String map = b.page("/campaign");
        assertThat(map).contains("Sector 1", "Shallows", "Abyss", "aria-label=\"Level 1-2, locked\"");
        assertThat(b.go(post("/campaign/1-2")).getStatus()).isEqualTo(403);
        assertThat(b.go(post("/campaign/9-9")).getStatus()).isEqualTo(404);
        String url = b.go(post("/campaign/1-1")).getHeader("Location");
        String page = b.page(url);
        assertThat(page).contains("Level 1-1", "sector-1", "data-elapsed=");
        for (int i = 0; i < 40 && page.contains(">AI step<"); i++) page = b.go(post(url + "/agent")).getContentAsString();
        assertThat(page).contains("Station cleared", "aria-label=\"1 of 3 stars\"", "The AI helped", "Next: level 1-2");
        b.page(url);
        map = b.page("/campaign");
        assertThat(map).contains("aria-label=\"Level 1-1, 1 of 3 stars\"", "aria-label=\"Level 1-2\"", "<strong>1</strong> / 90 stars");
        assertThat(b.go(post("/campaign/1-2")).getStatus()).isEqualTo(303);
    }
}
