package com.blackwater.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import com.blackwater.engine.*;
import com.fasterxml.jackson.databind.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;

@SpringBootTest
@AutoConfigureMockMvc
class GameApiTest {
    private static final Set<String> LIVE_FIELDS = Set.of("id", "status", "position", "power", "actions", "config",
            "rooms", "cores", "knownSafe", "collected", "braced", "readings", "pings", "knownHazards", "scanned");

    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired ObjectMapper json;

    private MockHttpServletResponse send(String path, String body) throws Exception {
        var request = post(path);
        if (body != null) request.contentType("application/json").content(body);
        return mvc.perform(request).andReturn().getResponse();
    }

    private JsonNode ok(String path, String body) throws Exception {
        MockHttpServletResponse r = send(path, body);
        assertThat(r.getStatus()).as(r.getContentAsString()).isBetween(200, 201);
        return json.readTree(r.getContentAsString());
    }

    private JsonNode create(long seed) throws Exception {
        return ok("/api/games", "{\"mode\":\"expert\",\"seed\":" + seed + "}");
    }

    private static String url(JsonNode game) {
        return "/api/games/" + game.get("id").asText();
    }

    private static Set<String> fields(JsonNode node) {
        Set<String> names = new TreeSet<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }

    @Test
    void createReturns201AndGetReturnsTheSameView() throws Exception {
        MockHttpServletResponse r = send("/api/games", null);
        assertThat(r.getStatus()).isEqualTo(201);
        JsonNode game = json.readTree(r.getContentAsString());
        String got = mvc.perform(get(url(game))).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(got)).isEqualTo(game);
        assertThat(game.get("power").asInt()).isEqualTo(17);
        assertThat(game.get("rooms")).hasSize(16);
        assertThat(fields(game.get("readings").get("0"))).containsExactlyInAnyOrder("pressure", "static", "vibration", "count");
        assertThat(ok("/api/games", "{}").get("id")).isNotEqualTo(game.get("id"));
    }

    @Test
    void sameSeedGivesSameBlueprint() throws Exception {
        JsonNode a = create(7);
        JsonNode b = create(7);
        assertThat(a.get("rooms")).isEqualTo(b.get("rooms"));
        assertThat(a.get("cores")).isEqualTo(b.get("cores"));
        assertThat(a.get("id")).isNotEqualTo(b.get("id"));
    }

    /** Wanders at random and checks every response: only allowed fields, only entered hazards, seed only at the end. */
    @Test
    void liveResponsesNeverLeakHazardsOrSeed() throws Exception {
        Random random = new Random(1);
        int ended = 0;
        for (long seed = 100; seed < 150; seed++) {
            JsonNode game = create(seed);
            for (int turn = 0; turn < 40 && game.get("status").asText().equals("ACTIVE"); turn++) {
                assertThat(fields(game)).isEqualTo(new TreeSet<>(LIVE_FIELDS));
                assertThat(fields(game.get("readings"))).containsAll(fields(game.get("knownHazards")));
                for (JsonNode room : game.get("rooms")) {
                    assertThat(fields(room)).containsExactlyInAnyOrder("id", "x", "y", "neighbours");
                }
                JsonNode near = game.get("rooms").get(game.get("position").asInt()).get("neighbours");
                game = ok(url(game) + "/move", "{\"room\":" + near.get(random.nextInt(near.size())) + "}");
            }
            if (!game.get("status").asText().equals("ACTIVE")) {
                ended++;
                assertThat(game.get("seed").asLong()).isEqualTo(seed);
                assertThat(game.get("knownHazards")).hasSize(6);
            }
        }
        assertThat(ended).isEqualTo(50);
    }

    @Test
    void pingAndBraceSpendPower() throws Exception {
        JsonNode game = create(3);
        game = ok(url(game) + "/ping", null);
        assertThat(game.get("power").asInt()).isEqualTo(16);
        assertThat(game.get("pings").has("0")).isTrue();
        Set<Integer> safe = new TreeSet<>(List.of(0));
        game.get("rooms").get(0).get("neighbours").forEach(n -> safe.add(n.asInt()));
        game.get("cores").forEach(n -> safe.add(n.asInt()));
        for (JsonNode n : game.get("rooms").get(0).get("neighbours")) {
            for (JsonNode far : game.get("rooms").get(n.asInt()).get("neighbours")) {
                if (safe.contains(far.asInt())) continue;
                ok(url(game) + "/move", "{\"room\":" + n + "}");
                game = ok(url(game) + "/brace", "{\"room\":" + far + "}");
                assertThat(game.get("power").asInt()).isEqualTo(10);
                assertThat(game.get("braced").get(0).asInt()).isEqualTo(far.asInt());
                return;
            }
        }
        throw new AssertionError("seed 3 has no room to brace");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "-", value = {
            "move | -", "move | {}", "move | {\"room\":null}", "move | {\"room\":\"1\"}", "move | {\"room\":1.5}",
            "move | nonsense", "move | {\"room\":99}", "move | {\"room\":-1}", "move | {\"room\":0}",
            "move | {\"room\":99999999999}", "brace | {}", "brace | {\"room\":0}"})
    void badActionsReturn400AndChangeNothing(String action, String body) throws Exception {
        JsonNode game = create(5);
        MockHttpServletResponse r = send(url(game) + "/" + action, body);
        problem(r, 400);
        String after = mvc.perform(get(url(game))).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(after)).isEqualTo(game);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"{\"seed\":-1}", "{\"seed\":9007199254740992}", "{\"seed\":1.5}", "{\"seed\":\"7\"}", "{\"mode\":\"easy\"}", "{"})
    void badSeedsReturn400(String body) throws Exception {
        problem(send("/api/games", body), 400);
    }

    @Test
    void largestSeedIsAccepted() throws Exception {
        create(GameService.MAX_SEED);
    }

    @Test
    void unknownGamesReturn404AndWrongMethodReturns405() throws Exception {
        problem(mvc.perform(get("/api/games/nope")).andReturn().getResponse(), 404);
        problem(send("/api/games/nope/ping", null), 404);
        problem(send("/api/games/nope/move", "{\"room\":1}"), 404);
        problem(mvc.perform(get(url(create(1)) + "/move")).andReturn().getResponse(), 405);
    }

    @Test
    void agentPlaysToTheEndWithReasonsAndWithoutLeaks() throws Exception {
        JsonNode game = create(7);
        String url = url(game);
        while (game.get("status").asText().equals("ACTIVE")) {
            JsonNode step = ok(url + "/agent-step", null);
            game = step.get("game");
            assertThat(step.get("explanation").asText()).isNotBlank();
            assertThat(step.get("winChance").asDouble()).isBetween(0.0, 1.0);
            boolean live = game.get("status").asText().equals("ACTIVE");
            assertThat(step.get("belief").isNull()).isEqualTo(!live);
            if (live) {
                assertThat(fields(game)).isEqualTo(new TreeSet<>(LIVE_FIELDS));
                assertThat(step.get("belief").get("rooms")).hasSize(16);
            }
        }
        problem(send(url + "/agent-step", null), 400);
        problem(send("/api/games/nope/agent-step", null), 404);
    }

    @Test
    void normalGamesAllowScanButNotExpertActions() throws Exception {
        JsonNode game = ok("/api/games", "{\"seed\":3}");
        problem(send(url(game) + "/ping", null), 400);
        problem(send(url(game) + "/brace", "{\"room\":5}"), 400);
        problem(send(url(create(3)) + "/scan", "{\"room\":5}"), 400);
        assertThat(fields(game)).isEqualTo(new TreeSet<>(LIVE_FIELDS));
        while (game.get("status").asText().equals("ACTIVE")) {
            assertThat(game.has("seed")).isFalse();
            Set<String> found = fields(game.get("readings"));
            found.addAll(fields(game.get("scanned")));
            assertThat(found).containsAll(fields(game.get("knownHazards")));
            game = ok(url(game) + "/agent-step", null).get("game");
        }
        assertThat(game.get("knownHazards")).hasSize(6);
    }

    private void problem(MockHttpServletResponse r, int status) throws Exception {
        assertThat(r.getStatus()).isEqualTo(status);
        JsonNode body = json.readTree(r.getContentAsString());
        assertThat(body.get("detail").asText()).isNotBlank().doesNotContain("com.blackwater", "Exception");
        assertThat(body.has("trace")).isFalse();
    }

    @Test
    void simultaneousPingsOnOneGameSucceedOnce() throws Exception {
        JsonNode game = create(9);
        List<Callable<Integer>> calls = Collections.nCopies(24, () -> send(url(game) + "/ping", null).getStatus());
        int succeeded = 0;
        try (ExecutorService pool = Executors.newFixedThreadPool(12)) {
            for (Future<Integer> f : pool.invokeAll(calls)) if (f.get() == 200) succeeded++;
        }
        assertThat(succeeded).isEqualTo(1);
        JsonNode after = json.readTree(mvc.perform(get(url(game))).andReturn().getResponse().getContentAsString());
        assertThat(after.get("power").asInt()).isEqualTo(16);
    }
}
