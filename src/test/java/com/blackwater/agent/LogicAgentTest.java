package com.blackwater.agent;

import static org.assertj.core.api.Assertions.*;

import com.blackwater.engine.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class LogicAgentTest {
    
    private final GameEngine engine = new GameEngine();
    private final LogicAgent agent = new LogicAgent();

    private static Layout truth(GameConfig config, long seed) {
        int[] masks = new int[4];
        new StationGenerator().generate(config, seed).hazards().forEach((room, type) -> masks[type.ordinal()] |= 1 << room);
        return new Layout(masks[0], masks[1], masks[2], masks[3]);
    }

    /** The real layout must survive every clue, including pings and braces, however the game is played. */
    @ParameterizedTest
    @EnumSource(Ruleset.class)
    void trueLayoutIsNeverRuledOut(Ruleset rules) {
        GameConfig config = GameConfig.of(rules);
        for (long seed = 0; seed < 200; seed++) {
            Random random = new Random(seed);
            Layout truth = truth(config, seed);
            GameState state = engine.newGame(config, seed);
            PlayerView view = engine.view(state);
            while (view.status() == Status.ACTIVE) {
                assertThat(Layouts.consistentWith(view)).contains(truth);
                List<Integer> near = List.copyOf(view.map().neighbours(view.position()));
                int room = near.get(random.nextInt(near.size()));
                Action action = switch (random.nextInt(4)) {
                    case 0 -> new Action.Ping();
                    case 1 -> rules == Ruleset.EXPERT ? new Action.Brace(room) : new Action.Scan(room);
                    default -> new Action.Move(room);
                };
                try {
                    view = engine.apply(state, action);
                } catch (IllegalActionException e) {
                    if (view.scanned().getOrDefault(room, false)) room = near.stream().filter(view.readings()::containsKey).findFirst().orElse(room);
                    if (view.scanned().getOrDefault(room, false)) break;
                    view = engine.apply(state, new Action.Move(room));
                }
            }
        }
    }

    /** Rooms called 20-40% risky should be hazardous 20-40% of the time, and so on. */
    @ParameterizedTest
    @EnumSource(Ruleset.class)
    void statedRisksMatchReality(Ruleset rules) {
        GameConfig config = GameConfig.of(rules);
        double[] expected = new double[5];
        int[] actual = new int[5];
        int[] seen = new int[5];
        for (long seed = 5_000; seed < (rules == Ruleset.NORMAL ? 13_000 : 6_000); seed++) {
            Layout truth = truth(config, seed);
            GameState state = engine.newGame(config, seed);
            PlayerView view = engine.view(state);
            for (int room : view.map().neighbours(0)) {
                view = engine.apply(state, new Action.Move(room));
                for (var belief : BeliefMap.of(view).rooms()) {
                    boolean hazard = (truth.all() >> belief.room() & 1) == 1;
                    switch (belief.knowledge()) {
                        case SAFE -> assertThat(hazard).isFalse();
                        case DANGEROUS -> assertThat(hazard).isTrue();
                        case UNKNOWN -> {
                            int bin = Math.min(4, (int) (belief.risk() * 5));
                            expected[bin] += belief.risk();
                            seen[bin]++;
                            if (hazard) actual[bin]++;
                        }
                    }
                }
                view = engine.apply(state, new Action.Move(0));
            }
        }
        for (int i = 0; i < 5; i++) {
            System.out.printf("Calibration %s bin %d: predicted %.3f, actual %.3f, rooms %d%n", rules, i,
                    expected[i] / seen[i], actual[i] / (double) seen[i], seen[i]);
            if (seen[i] < 100) continue;
            assertThat(actual[i] / (double) seen[i]).isCloseTo(expected[i] / seen[i], within(0.06));
        }
    }

    /** Never enters a proven hazard, never gambles while a certain plan exists, and never loses one. */
    @ParameterizedTest
    @EnumSource(Ruleset.class)
    void certainPlansAlwaysWinAndProvenHazardsAreNeverEntered(Ruleset rules) {
        GameConfig config = GameConfig.of(rules);
        int certain = 0;
        for (long seed = 0; seed < 300; seed++) {
            GameState state = engine.newGame(config, seed);
            PlayerView view = engine.view(state);
            boolean promised = false;
            while (view.status() == Status.ACTIVE) {
                Decision d = agent.decide(view);
                assertThat(d.winChance()).isBetween(0.0, 1.0 + 1e-9);
                promised |= d.winChance() > 1 - 1e-9;
                if (promised) assertThat(d.winChance()).isCloseTo(1, within(1e-9));
                if (d.action() instanceof Action.Move(int room) && !view.braced().contains(room)
                        && !view.readings().containsKey(room)) {
                    double risk = BeliefMap.of(view).rooms().get(room).risk();
                    assertThat(risk).isLessThan(1);
                    if (promised) assertThat(risk).isZero();
                }
                view = engine.apply(state, d.action());
            }
            if (promised) {
                certain++;
                assertThat(view.status()).as("seed %d", seed).isEqualTo(Status.ESCAPED);
            }
        }
        assertThat(certain).isGreaterThan(200);
    }

    @ParameterizedTest
    @EnumSource(Ruleset.class)
    void sameViewGivesSameDecisionAndFinishedGamesAreRefused(Ruleset rules) {
        GameConfig config = GameConfig.of(rules);
        GameState state = engine.newGame(config, 7);
        PlayerView view = engine.view(state);
        assertThat(agent.decide(view)).isEqualTo(new LogicAgent().decide(view));
        while (view.status() == Status.ACTIVE) view = engine.apply(state, agent.decide(view).action());
        PlayerView ended = view;
        assertThatThrownBy(() -> agent.decide(ended)).isInstanceOf(IllegalArgumentException.class);
    }

    private final GameConfig config = GameConfig.expert();

    @Test
    void startingBeliefIsBoundedAndSumsToSixHazards() {
        for (long seed = 0; seed < 50; seed++) {
            BeliefMap belief = BeliefMap.of(engine.view(engine.newGame(config, seed)));
            assertThat(belief.layouts()).isBetween(1, 7_560);
            assertThat(belief.rooms().stream().mapToDouble(BeliefMap.RoomBelief::risk).sum()).isCloseTo(6, within(1e-9));
        }
    }
}
