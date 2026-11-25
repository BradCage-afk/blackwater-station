package com.blackwater.engine;

import java.util.*;

/** Published rules about how stations are laid out. The AI may use these; they reveal nothing hidden. */
public final class StationRules {
    private StationRules() {}

    /** Rooms the player knows are free of hazards from the start: airlock, its neighbours, and cores. */
    public static Set<Integer> knownSafe(StationMap map, Set<Integer> cores) {
        Set<Integer> safe = new TreeSet<>(map.neighbours(StationMap.AIRLOCK));
        safe.add(StationMap.AIRLOCK);
        safe.addAll(cores);
        return safe;
    }

    /** True if at least one core cannot be reached through known-safe rooms alone. */
    public static boolean needsDeduction(StationMap map, Set<Integer> cores) {
        int[] distance = map.distances(StationMap.AIRLOCK, knownSafe(map, cores)::contains);
        return cores.stream().anyMatch(core -> distance[core] < 0);
    }

    /** True if a hazard-free tour of every core exists that leaves the configured power reserve. */
    public static boolean isFair(StationMap map, Set<Integer> cores, Set<Integer> hazardRooms, GameConfig config) {
        int moves = tourLength(map, cores, hazardRooms);
        return moves >= 0 && moves * config.moveCost() <= config.power() - config.powerReserve();
    }

    /** Fewest moves to visit all cores and return while avoiding hazards; -1 if impossible. */
    public static int tourLength(StationMap map, Set<Integer> cores, Set<Integer> hazardRooms) {
        Map<Integer, int[]> distances = new HashMap<>();
        distances.put(StationMap.AIRLOCK, map.distances(StationMap.AIRLOCK, r -> !hazardRooms.contains(r)));
        for (int core : cores) {
            if (distances.get(StationMap.AIRLOCK)[core] < 0) return -1;
            distances.put(core, map.distances(core, r -> !hazardRooms.contains(r)));
        }
        return shortest(StationMap.AIRLOCK, new TreeSet<>(cores), distances);
    }

    private static int shortest(int at, Set<Integer> remaining, Map<Integer, int[]> distances) {
        if (remaining.isEmpty()) return distances.get(at)[StationMap.AIRLOCK];
        int best = Integer.MAX_VALUE;
        for (int next : remaining) {
            Set<Integer> rest = new TreeSet<>(remaining);
            rest.remove(next);
            best = Math.min(best, distances.get(at)[next] + shortest(next, rest, distances));
        }
        return best;
    }
}
