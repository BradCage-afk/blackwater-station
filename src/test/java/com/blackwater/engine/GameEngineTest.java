package com.blackwater.engine;

import static org.assertj.core.api.Assertions.*;

import java.util.*;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/**
 * Fixed station: 0-1, 0-2, 0-3, 1-4, 4-5, 2-6, 6-7, 3-8.
 * Core at 4. Breach at 5, live cable at 6, unstable chamber at 8.
 */
class GameEngineTest {
    private final GameEngine engine = new GameEngine();

    private static StationMap map() {
        int[][] links = {{0, 1}, {0, 2}, {0, 3}, {1, 4}, {4, 5}, {2, 6}, {6, 7}, {3, 8}};
        List<Room> rooms = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            SortedSet<Integer> n = new TreeSet<>();
            for (int[] l : links) {
                if (l[0] == i) n.add(l[1]);
                if (l[1] == i) n.add(l[0]);
            }
            rooms.add(new Room(i, 0, 0, n));
        }
        return new StationMap(rooms);
    }

    private static GameState game(int power) {
        GameConfig config = new GameConfig(power, 0, 1, 2, 3, 1, 1, 2);
        return new GameState(config, new Station(map(), new TreeSet<>(Set.of(4)), new TreeMap<>(Map.of(
                5, Hazard.BREACH, 6, Hazard.LIVE_CABLE, 8, Hazard.UNSTABLE_CHAMBER))));
    }

    private PlayerView play(GameState s, Action... actions) {
        for (Action a : actions) engine.apply(s, a);
        return engine.view(s);
    }

    private static Action move(int room) { return new Action.Move(room); }
    private static Action brace(int room) { return new Action.Brace(room); }

    @Test
    void readingsMatchAdjacentHazardTypes() {
        GameState s = game(30);
        PlayerView v = play(s, move(2), move(0), move(3), move(0), move(1), move(4));
        assertThat(v.readings()).containsOnly(
                entry(0, new Percepts(false, false, false)), entry(1, new Percepts(false, false, false)),
                entry(4, new Percepts(true, false, false)), entry(2, new Percepts(false, true, false)),
                entry(3, new Percepts(false, false, true)));
        assertThat(v.power()).isEqualTo(24);
    }

    @Test
    void collectingCoreAndReturningWins() {
        GameState s = game(30);
        assertThat(play(s, move(1), move(0)).status()).isEqualTo(Status.ACTIVE);
        PlayerView v = play(s, move(1), move(4), move(1), move(0));
        assertThat(v.collected()).containsExactly(4);
        assertThat(v.status()).isEqualTo(Status.ESCAPED);
    }

    @Test
    void reachingAirlockOnLastPowerWins() {
        assertThat(play(game(4), move(1), move(4), move(1), move(0)).status()).isEqualTo(Status.ESCAPED);
    }

    @Test
    void runningOutElsewhereLoses() {
        assertThat(play(game(3), move(1), move(4), move(1)).status()).isEqualTo(Status.OUT_OF_POWER);
    }

    @Test
    void unbracedHazardDestroysDroneEvenOnLastPower() {
        assertThat(play(game(2), move(2), move(6)).status()).isEqualTo(Status.DESTROYED);
    }

    @Test
    void bracedHazardIsPassableStillReadsAndBecomesKnown() {
        GameState s = game(30);
        PlayerView v = play(s, move(2), brace(6));
        assertThat(v.knownHazards()).isEmpty();
        assertThat(v.power()).isEqualTo(26);
        v = play(s, move(6), move(7));
        assertThat(v.status()).isEqualTo(Status.ACTIVE);
        assertThat(v.readings().get(7).electricStatic()).isTrue();
        assertThat(v.knownHazards()).containsOnly(entry(6, Hazard.LIVE_CABLE));
    }

    @Test
    void pingCountsHazardsWithinTwoRooms() {
        GameState s = game(30);
        PlayerView v = play(s, new Action.Ping());
        assertThat(v.pings()).containsOnly(entry(0, 2));
        assertThat(v.power()).isEqualTo(28);
    }

    @Test
    void illegalActionsAreRejectedWithoutChangingState() {
        rejected(game(30), move(4), "not adjacent");
        rejected(game(30), move(0), "not adjacent");
        rejected(game(30), move(99), "No such room");
        rejected(game(30), brace(-1), "No such room");
        rejected(game(30), brace(1), "known to be safe");
        rejected(game(1), new Action.Ping(), "Not enough power");
        rejected(after(move(2)), brace(0), "already entered");
        rejected(after(move(2), brace(6)), brace(6), "already braced");
        rejected(after(new Action.Ping()), new Action.Ping(), "already pinged");
        rejected(after(move(2), move(6)), move(2), "game is over");
        rejected(after(move(1), move(4), move(1), move(0)), move(1), "game is over");
    }

    private GameState after(Action... actions) {
        GameState s = game(30);
        play(s, actions);
        return s;
    }

    private void rejected(GameState s, Action action, String message) {
        PlayerView before = engine.view(s);
        assertThatThrownBy(() -> engine.apply(s, action))
                .isInstanceOf(IllegalActionException.class).hasMessageContaining(message);
        assertThat(engine.view(s)).isEqualTo(before);
    }

    private static GameState normalGame() {
        GameConfig config = new GameConfig(20, 0, 1, 2, 5, 1, 2, 2, Ruleset.NORMAL, 2);
        return new GameState(config, new Station(map(), new TreeSet<>(Set.of(4)), new TreeMap<>(Map.of(
                5, Hazard.FLOODED, 6, Hazard.FLOODED))));
    }

    @Test
    void normalRulesCountAndScan() {
        GameState s = normalGame();
        assertThat(engine.view(s).readings().get(0).count()).isZero();
        PlayerView v = play(s, move(2));
        assertThat(v.readings().get(2)).isEqualTo(new Percepts(false, false, false, 1));
        assertThat(v.knownHazards()).isEmpty();
        v = play(s, new Action.Scan(6));
        assertThat(v.power()).isEqualTo(17);
        assertThat(v.scanned()).containsOnly(entry(6, true));
        assertThat(v.knownHazards()).containsOnly(entry(6, Hazard.FLOODED));
        rejected(s, move(6), "is flooded");
        rejected(s, new Action.Scan(6), "already scanned");
        rejected(s, new Action.Scan(0), "already entered");
        rejected(s, new Action.Scan(7), "not adjacent");
        rejected(s, new Action.Ping(), "not part of this mode");
        rejected(s, brace(6), "not part of this mode");
        rejected(game(30), new Action.Scan(1), "not part of this mode");
        v = play(s, move(0), move(3), new Action.Scan(8), move(8));
        assertThat(v.scanned()).containsEntry(8, false);
        assertThat(v.status()).isEqualTo(Status.ACTIVE);
        assertThat(play(normalGame(), move(2), move(6)).status()).isEqualTo(Status.DESTROYED);
    }

    @Test
    void viewHidesHazardsUntilTheEndThenRevealsAll() {
        GameState s = game(30);
        assertThat(engine.view(s).knownHazards()).isEmpty();
        assertThat(play(s, move(2)).knownHazards()).isEmpty();
        assertThat(play(s, move(6)).knownHazards()).containsOnlyKeys(5, 6, 8);
    }

    @Test
    void viewIsAnImmutableSnapshot() {
        GameState s = game(30);
        PlayerView old = engine.view(s);
        play(s, move(1), move(4));
        assertThat(old.position()).isZero();
        assertThat(old.collected()).isEmpty();
        assertThat(old.readings()).containsOnlyKeys(0);
        List<Consumer<PlayerView>> edits = List.of(v -> v.collected().add(1), v -> v.cores().add(1),
                v -> v.knownHazards().clear(), v -> v.readings().clear());
        for (var edit : edits) {
            assertThatThrownBy(() -> edit.accept(old)).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Test
    void shortestPerfectTourWinsEveryGeneratedGame() {
        for (long seed = 0; seed < 200; seed++) {
            GameState s = engine.newGame(GameConfig.expert(), seed);
            int expected = StationRules.tourLength(s.station.map(), s.station.cores(), s.station.hazards().keySet());
            PlayerView v = walkBestTour(s);
            assertThat(v.status()).isEqualTo(Status.ESCAPED);
            assertThat(v.actions()).isEqualTo(expected);
            assertThat(v.power()).isGreaterThanOrEqualTo(4);
        }
    }

    private PlayerView walkBestTour(GameState s) {
        List<List<Integer>> orders = new ArrayList<>();
        for (int a : s.station.cores()) for (int b : s.station.cores()) for (int c : s.station.cores()) {
            if (a != b && b != c && a != c) orders.add(List.of(a, b, c, 0));
        }
        List<Integer> best = orders.stream().map(o -> route(s, o)).min(Comparator.comparingInt(List::size)).orElseThrow();
        for (int room : best) engine.apply(s, move(room));
        return engine.view(s);
    }

    private static List<Integer> route(GameState s, List<Integer> stops) {
        List<Integer> path = new ArrayList<>();
        int at = 0;
        for (int stop : stops) {
            int[] d = s.station.map().distances(stop, r -> !s.station.hazards().containsKey(r));
            while (at != stop) {
                int here = at;
                at = s.station.map().neighbours(here).stream().filter(n -> d[n] == d[here] - 1).findFirst().orElseThrow();
                path.add(at);
            }
        }
        return path;
    }
}
