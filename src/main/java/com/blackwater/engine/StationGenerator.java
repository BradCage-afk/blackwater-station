package com.blackwater.engine;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Builds a station from a seed. For a fixed map and cores, every fair hazard layout is equally
 * likely (rejection sampling), so counting consistent layouts gives exact probabilities.
 */
public final class StationGenerator {
    private static final int SIDE = 4;
    private static final int ROOMS = SIDE * SIDE;
    private static final int EXTRA_CORRIDORS = 9;
    private static final int MAX_DEGREE = 4;
    private static final int AIRLOCK_DEGREE = 3;
    private static final int HAZARD_ATTEMPTS = 2_000;
    private static final int STATION_ATTEMPTS = 2_000;

    public Station generate(GameConfig config, long seed) {
        Random random = new Random(seed);
        for (int i = 0; i < STATION_ATTEMPTS; i++) {
            StationMap map = buildMap(random);
            if (map == null) continue;
            SortedSet<Integer> cores = placeCores(map, config, random);
            if (!StationRules.isInteresting(map, cores, config)) continue;
            SortedMap<Integer, Hazard> hazards = placeHazards(map, cores, config, random);
            if (hazards != null) return new Station(map, cores, hazards);
        }
        throw new IllegalStateException("no fair station found for seed " + seed);
    }

    private SortedSet<Integer> placeCores(StationMap map, GameConfig config, Random random) {
        Set<Integer> inner = StationRules.knownSafe(map, Set.of());
        List<Integer> outer = outsideOf(map, inner);
        Collections.shuffle(outer, random);
        return new TreeSet<>(outer.subList(0, config.coreCount()));
    }

    private SortedMap<Integer, Hazard> placeHazards(StationMap map, Set<Integer> cores, GameConfig config, Random random) {
        List<Integer> candidates = outsideOf(map, StationRules.knownSafe(map, cores));
        for (int i = 0; i < HAZARD_ATTEMPTS; i++) {
            Collections.shuffle(candidates, random);
            SortedMap<Integer, Hazard> hazards = new TreeMap<>();
            for (Hazard type : config.rules().hazards()) {
                for (int k = 0; k < config.hazardsPerType(); k++) {
                    hazards.put(candidates.get(hazards.size()), type);
                }
            }
            if (StationRules.isFair(map, cores, hazards.keySet(), config)) return hazards;
        }
        return null;
    }

    private static List<Integer> outsideOf(StationMap map, Set<Integer> excluded) {
        return IntStream.range(0, map.size()).filter(r -> !excluded.contains(r)).boxed()
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /** A spanning tree over a jittered grid plus extra corridors; null if the draw is unusable. */
    private StationMap buildMap(Random random) {
        List<int[]> corridors = possibleCorridors(random);
        Collections.shuffle(corridors, random);
        List<SortedSet<Integer>> links = new ArrayList<>();
        for (int i = 0; i < ROOMS; i++) links.add(new TreeSet<>());
        int[] group = IntStream.range(0, ROOMS).toArray();
        List<int[]> unused = new ArrayList<>();
        int joined = 0;
        for (int[] c : corridors) {
            if (group[c[0]] != group[c[1]] && hasSpace(links, c)) {
                int old = group[c[1]];
                int merged = group[c[0]];
                for (int i = 0; i < ROOMS; i++) if (group[i] == old) group[i] = merged;
                link(links, c);
                joined++;
            } else {
                unused.add(c);
            }
        }
        if (joined != ROOMS - 1) return null;
        int extras = 0;
        for (int[] c : unused) {
            if (extras < EXTRA_CORRIDORS && hasSpace(links, c)) {
                link(links, c);
                extras++;
            }
        }
        List<Integer> airlocks = IntStream.range(0, ROOMS)
                .filter(r -> onEdge(r) && links.get(r).size() == AIRLOCK_DEGREE).boxed().toList();
        if (airlocks.isEmpty()) return null;
        StationMap map = numbered(links, airlocks.get(random.nextInt(airlocks.size())), random);
        return StationRules.hasNoDeadEnds(map) ? map : null;
    }

    /** Orthogonal corridors, plus one diagonal per cell so corridors never cross. */
    private static List<int[]> possibleCorridors(Random random) {
        List<int[]> result = new ArrayList<>();
        for (int r = 0; r < SIDE; r++) {
            for (int c = 0; c < SIDE; c++) {
                int id = r * SIDE + c;
                if (c + 1 < SIDE) result.add(new int[]{id, id + 1});
                if (r + 1 < SIDE) result.add(new int[]{id, id + SIDE});
                if (c + 1 < SIDE && r + 1 < SIDE) {
                    result.add(random.nextBoolean() ? new int[]{id, id + SIDE + 1} : new int[]{id + 1, id + SIDE});
                }
            }
        }
        return result;
    }

    /** Renumbers so the airlock is room 0 and the remaining ids say nothing about position. */
    private static StationMap numbered(List<SortedSet<Integer>> links, int airlock, Random random) {
        List<Integer> order = IntStream.range(0, ROOMS).filter(r -> r != airlock).boxed()
                .collect(Collectors.toCollection(ArrayList::new));
        Collections.shuffle(order, random);
        order.add(0, airlock);
        int[] newId = new int[ROOMS];
        for (int i = 0; i < ROOMS; i++) newId[order.get(i)] = i;
        List<Room> rooms = new ArrayList<>();
        for (int old : order) {
            SortedSet<Integer> neighbours = new TreeSet<>();
            for (int n : links.get(old)) neighbours.add(newId[n]);
            int x = 125 + 250 * (old % SIDE) + random.nextInt(-45, 46);
            int y = 125 + 250 * (old / SIDE) + random.nextInt(-45, 46);
            rooms.add(new Room(newId[old], x, y, Collections.unmodifiableSortedSet(neighbours)));
        }
        return new StationMap(rooms);
    }

    private static boolean onEdge(int room) {
        int r = room / SIDE;
        int c = room % SIDE;
        return r == 0 || c == 0 || r == SIDE - 1 || c == SIDE - 1;
    }

    private static boolean hasSpace(List<SortedSet<Integer>> links, int[] c) {
        return links.get(c[0]).size() < MAX_DEGREE && links.get(c[1]).size() < MAX_DEGREE;
    }

    private static void link(List<SortedSet<Integer>> links, int[] c) {
        links.get(c[0]).add(c[1]);
        links.get(c[1]).add(c[0]);
    }
}
