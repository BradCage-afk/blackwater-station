package com.blackwater.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.blackwater.engine.*;
import java.util.*;
import java.util.function.*;
import java.util.stream.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Plays 1,000 stations with each agent and prints the results. */
class SimulationTest {
    private record Result(Status status, int actions, int power) {}

    @ParameterizedTest
    @EnumSource(Ruleset.class)
    void logicAgentBeatsTheBaselines(Ruleset rules) {
        double logic = run(rules, "Logic AI", seed -> new LogicAgent());
        double ignore = run(rules, "Ignore clues, check every room", seed -> SimulationTest::ignoreClues);
        double random = run(rules, "Random moves", RandomAgent::new);
        assertThat(logic).isGreaterThan(0.95);
        assertThat(ignore).isLessThan(0.6);
        assertThat(random).isLessThan(0.05);
    }

    private static double run(Ruleset rules, String name, LongFunction<Agent> agents) {
        GameConfig config = GameConfig.of(rules);
        List<Result> results = LongStream.range(0, 1_000).parallel().mapToObj(seed -> {
            GameEngine engine = new GameEngine();
            GameState state = engine.newGame(config, seed);
            PlayerView view = engine.view(state);
            Agent agent = agents.apply(seed);
            while (view.status() == Status.ACTIVE) view = engine.apply(state, agent.decide(view).action());
            return new Result(view.status(), view.actions(), view.power());
        }).toList();
        Map<Status, Long> ends = results.stream().collect(Collectors.groupingBy(Result::status, TreeMap::new, Collectors.counting()));
        double wins = results.stream().filter(r -> r.status() == Status.ESCAPED).count() / 1000.0;
        double actions = results.stream().mapToInt(Result::actions).average().orElseThrow();
        double left = results.stream().filter(r -> r.status() == Status.ESCAPED).mapToInt(Result::power).average().orElse(0);
        System.out.printf("SIM %s %s: %.1f%% wins, %.1f actions, %.1f power left on wins, %s%n", rules, name, wins * 100, actions, left, ends);
        return wins;
    }

    /** Heads for the nearest core by map distance, bracing or scanning each unknown room on the way. */
    private static Decision ignoreClues(PlayerView view) {
        Set<Integer> goals = new TreeSet<>(view.cores());
        goals.removeAll(view.collected());
        if (goals.isEmpty()) goals.add(StationMap.AIRLOCK);
        boolean normal = view.config().rules() == Ruleset.NORMAL;
        IntPredicate passable = r -> !normal || !view.knownHazards().containsKey(r);
        int[] from = view.map().distances(view.position(), passable);
        int goal = goals.stream().filter(r -> from[r] >= 0).min(Comparator.comparingInt(r -> from[r])).orElseThrow();
        int[] to = view.map().distances(goal, passable);
        int next = view.map().neighbours(view.position()).stream()
                .filter(n -> to[n] >= 0 && to[n] == to[view.position()] - 1).findFirst().orElseThrow();
        boolean open = StationRules.knownSafe(view.map(), view.cores()).contains(next) || view.readings().containsKey(next)
                || view.braced().contains(next) || view.scanned().containsKey(next);
        int cost = normal ? view.config().scanCost() : view.config().braceCost();
        if (open || view.power() < cost) return new Decision(new Action.Move(next), "", 0);
        return new Decision(normal ? new Action.Scan(next) : new Action.Brace(next), "", 0);
    }
}
