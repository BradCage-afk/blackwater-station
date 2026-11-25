package com.blackwater.engine;

import java.util.*;

/** A complete station, including hidden hazards. Never send this to a client or an agent. */
public record Station(StationMap map, SortedSet<Integer> cores, SortedMap<Integer, Hazard> hazards) {
    public Station {
        cores = Collections.unmodifiableSortedSet(new TreeSet<>(cores));
        hazards = Collections.unmodifiableSortedMap(new TreeMap<>(hazards));
    }

    /** Automatic readings. Bracing a hazard makes it passable but does not silence it. */
    public Percepts perceptsAt(int room) {
        if (hazards.containsValue(Hazard.FLOODED)) {
            int count = (int) map.neighbours(room).stream().filter(hazards::containsKey).count();
            return new Percepts(false, false, false, count);
        }
        Set<Hazard> near = EnumSet.noneOf(Hazard.class);
        for (int n : map.neighbours(room)) {
            if (hazards.containsKey(n)) near.add(hazards.get(n));
        }
        return new Percepts(near.contains(Hazard.BREACH), near.contains(Hazard.LIVE_CABLE),
                near.contains(Hazard.UNSTABLE_CHAMBER));
    }

    /** Number of hazards of any type within range corridors, including the room itself. */
    public int hazardsWithin(int room, int range) {
        int[] distance = map.distances(room, r -> true);
        return (int) hazards.keySet().stream().filter(h -> distance[h] <= range).count();
    }
}
