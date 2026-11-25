package com.blackwater.agent;

import com.blackwater.engine.*;
import java.util.*;
import java.util.stream.IntStream;

/** Enumerates every fair hazard layout that agrees with all the clues in a view. */
final class Layouts {
    private Layouts() {}

    static List<Layout> consistentWith(PlayerView view) {
        StationMap map = view.map();
        Set<Integer> safe = StationRules.knownSafe(map, view.cores());
        int candidates = 0;
        for (int room = 0; room < map.size(); room++) {
            boolean provenClear = safe.contains(room) || Boolean.FALSE.equals(view.scanned().get(room))
                    || view.readings().containsKey(room) && !view.knownHazards().containsKey(room);
            if (!provenClear) candidates |= 1 << room;
        }
        Map<Integer, Boolean> fair = new HashMap<>();
        List<Layout> result = new ArrayList<>();
        for (Layout layout : all(candidates, view.config())) {
            if (matches(layout, view) && fair.computeIfAbsent(layout.all(),
                    mask -> StationRules.isFair(map, view.cores(), rooms(mask), view.config()))) {
                result.add(layout);
            }
        }
        return result;
    }

    private static List<Layout> all(int candidates, GameConfig config) {
        int each = config.hazardsPerType();
        if (config.rules() == Ruleset.NORMAL) {
            return choose(candidates, each).stream().map(flooded -> new Layout(0, 0, 0, flooded)).toList();
        }
        List<Layout> result = new ArrayList<>();
        for (int breaches : choose(candidates, each)) {
            for (int cables : choose(candidates & ~breaches, each)) {
                for (int unstable : choose(candidates & ~breaches & ~cables, each)) {
                    result.add(new Layout(breaches, cables, unstable, 0));
                }
            }
        }
        return result;
    }

    private static boolean matches(Layout layout, PlayerView view) {
        for (var known : view.knownHazards().entrySet()) {
            int bit = 1 << known.getKey();
            int rooms = switch (known.getValue()) {
                case BREACH -> layout.breaches();
                case LIVE_CABLE -> layout.cables();
                case UNSTABLE_CHAMBER -> layout.unstable();
                case FLOODED -> layout.flooded();
            };
            if ((rooms & bit) == 0) return false;
        }
        for (var reading : view.readings().entrySet()) {
            Percepts p = reading.getValue();
            int felt = (p.pressure() ? 1 : 0) | (p.electricStatic() ? 2 : 0) | (p.vibration() ? 4 : 0)
                    | (p.count() == null ? 0 : p.count() << 3);
            if (layout.reading(mask(view.map().neighbours(reading.getKey()))) != felt) return false;
        }
        for (var ping : view.pings().entrySet()) {
            int near = within(view.map(), ping.getKey(), view.config().pingRange());
            if (Integer.bitCount(layout.all() & near) != ping.getValue()) return false;
        }
        return true;
    }

    /** All ways to pick a number of bits from a bit set. */
    static List<Integer> choose(int from, int count) {
        if (count == 0) return List.of(0);
        List<Integer> result = new ArrayList<>();
        for (int rest = from; rest != 0; ) {
            int bit = Integer.lowestOneBit(rest);
            rest &= ~bit;
            for (int others : choose(rest, count - 1)) result.add(bit | others);
        }
        return result;
    }

    static int mask(Collection<Integer> rooms) {
        int mask = 0;
        for (int room : rooms) mask |= 1 << room;
        return mask;
    }

    static Set<Integer> rooms(int mask) {
        Set<Integer> rooms = new TreeSet<>();
        IntStream.range(0, 32).filter(r -> (mask >> r & 1) == 1).forEach(rooms::add);
        return rooms;
    }

    static int within(StationMap map, int room, int range) {
        int[] distance = map.distances(room, r -> true);
        int mask = 0;
        for (int r = 0; r < distance.length; r++) if (distance[r] <= range) mask |= 1 << r;
        return mask;
    }
}
