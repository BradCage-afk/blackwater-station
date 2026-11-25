package com.blackwater.agent;

import com.blackwater.engine.*;
import java.util.*;

/**
 * Finds the plan most likely to finish. A plan walks to every remaining core and back, and for each
 * risky room on the way either braces it (expert only, costs power) or gambles on it (costs certainty).
 */
final class Planner {
    /** Chance the plan succeeds, and the power left if it does. */
    record Value(double chance, int powerLeft) {
        static final Value HOPELESS = new Value(0, 0);
    }

    /** {@code open} rooms can be entered without danger; masks are bit sets of room ids. */
    record Position(int room, int power, int cores, int open) {}

    private final GameConfig config;
    private final int[][] neighbours;

    Planner(PlayerView view) {
        config = view.config();
        neighbours = view.map().rooms().stream()
                .map(r -> r.neighbours().stream().mapToInt(Integer::intValue).toArray()).toArray(int[][]::new);
    }

    Value best(Position at, List<Layout> layouts) {
        if (at.power() <= 0) return Value.HOPELESS;
        int[] hazards = new int[layouts.size()];
        int possible = 0;
        for (int i = 0; i < hazards.length; i++) {
            hazards[i] = layouts.get(i).all();
            possible |= hazards[i];
        }
        int risky = possible & ~at.open();
        int everywhere = (1 << neighbours.length) - 1;
        if (cost(at, everywhere) < 0) return Value.HOPELESS;

        Map<Integer, Integer> distinct = new HashMap<>();
        for (int h : hazards) distinct.merge(h & risky, 1, Integer::sum);
        List<int[]> gambles = new ArrayList<>();
        for (int g = risky; ; g = (g - 1) & risky) {
            int clear = 0;
            for (var e : distinct.entrySet()) if ((e.getKey() & g) == 0) clear += e.getValue();
            if (clear > 0) gambles.add(new int[]{g, clear});
            if (g == 0) break;
        }
        gambles.sort(Comparator.<int[]>comparingInt(g -> -g[1]).thenComparingInt(g -> Integer.bitCount(g[0]))
                .thenComparingInt(g -> g[0]));
        for (int[] g : gambles) {
            int cost = cost(at, everywhere & ~risky | g[0]);
            if (cost >= 0) return new Value((double) g[1] / hazards.length, at.power() - cost);
        }
        return Value.HOPELESS;
    }

    /** Least power to finish, bracing any room not in {@code free}; -1 if it exceeds the power available. */
    private int cost(Position at, int free) {
        int cores = Integer.bitCount(at.cores());
        int brace = config.rules() == Ruleset.NORMAL ? 0 : Integer.bitCount(~free & (1 << neighbours.length) - 1);
        int rooms = neighbours.length;
        boolean[] done = new boolean[rooms << cores << brace];
        List<ArrayDeque<Integer>> buckets = new ArrayList<>();
        for (int i = 0; i <= at.power(); i++) buckets.add(new ArrayDeque<>());
        int allCores = (1 << cores) - 1;
        buckets.get(0).add(at.room());
        for (int spent = 0; spent <= at.power(); spent++) {
            ArrayDeque<Integer> bucket = buckets.get(spent);
            while (!bucket.isEmpty()) {
                int state = bucket.remove();
                if (done[state]) continue;
                done[state] = true;
                int room = state % rooms;
                int got = state / rooms & allCores;
                int braced = state / rooms >> cores;
                if (room == StationMap.AIRLOCK && got == allCores) return spent;
                for (int next : neighbours[room]) {
                    int bit = 1 << next;
                    int total = spent + config.moveCost();
                    int nextBraced = braced;
                    if ((free & bit) == 0) {
                        if (config.rules() == Ruleset.NORMAL) continue;
                        int index = 1 << Integer.bitCount(~free & (bit - 1));
                        if ((braced & index) == 0) total += config.braceCost();
                        nextBraced |= index;
                    }
                    int nextGot = (at.cores() & bit) == 0 ? got : got | 1 << Integer.bitCount(at.cores() & (bit - 1));
                    int nextState = next + rooms * (nextGot | nextBraced << cores);
                    if (total <= at.power() && !done[nextState]) buckets.get(total).add(nextState);
                }
            }
        }
        return -1;
    }
}
