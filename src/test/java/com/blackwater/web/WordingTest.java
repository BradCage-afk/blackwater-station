package com.blackwater.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.blackwater.agent.BeliefMap;
import com.blackwater.engine.*;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Plays into hazards on purpose and checks that the ending explains it in plain words. */
class WordingTest {
    private final GameEngine engine = new GameEngine();

    @Test
    void lossesNameTheHazardTheWarningAndTheOdds() {
        Map<Hazard, Integer> seen = new EnumMap<>(Hazard.class);
        int proven = 0;
        int guessed = 0;
        for (Ruleset rules : Ruleset.values()) {
            for (long seed = 0; seed < 120; seed++) {
                GameState state = engine.newGame(GameConfig.of(rules), seed);
                PlayerView before = engine.view(state);
                Random random = new Random(seed);
                Double risk = null;
                PlayerView v = before;
                while (v.status() == Status.ACTIVE) {
                    before = v;
                    List<Integer> near = List.copyOf(v.map().neighbours(v.position()));
                    int room = near.get(random.nextInt(near.size()));
                    if (v.scanned().getOrDefault(room, false)) room = v.position() == 0 ? near.get(0) : 0;
                    if (!near.contains(room)) break;
                    risk = BeliefMap.of(before).rooms().get(room).risk();
                    v = engine.apply(state, new Action.Move(room));
                }
                if (v.status() != Status.DESTROYED) continue;
                List<String> why = Wording.endCause(v, risk);
                Hazard hazard = v.knownHazards().get(v.position());
                seen.merge(hazard, 1, Integer::sum);
                assertThat(why).hasSize(3);
                assertThat(why.get(0)).contains(v.map().rooms().get(v.position()).label());
                assertThat(why.get(1)).containsAnyOf("warning of", "blind step");
                assertThat(why.get(2)).containsAnyOf("every station layout", "risk.");
                assertThat(String.join(" ", why)).doesNotContain("null", "NaN");
                if (risk > 1 - 1e-9) proven++; else guessed++;
            }
        }
        assertThat(seen.keySet()).containsExactlyInAnyOrder(Hazard.values());
        assertThat(proven).isPositive();
        assertThat(guessed).isPositive();
    }

    @Test
    void runningOutOfPowerSaysWhereItWent() {
        GameState state = engine.newGame(GameConfig.expert(), 7);
        PlayerView v = engine.apply(state, new Action.Ping());
        while (v.status() == Status.ACTIVE) v = engine.apply(state, new Action.Move(v.position() == 0 ? v.map().neighbours(0).first() : 0));
        assertThat(v.status()).isEqualTo(Status.OUT_OF_POWER);
        List<String> why = Wording.endCause(v, null);
        assertThat(why.get(0)).startsWith("The drone ran out of power").contains("3 cores still to collect");
        assertThat(why.get(1)).contains("16 on moves", "2 on pings", "save them for real guesses");
    }
}
