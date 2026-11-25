package com.blackwater.engine;

import java.util.*;

/**
 * Everything the player may know, and nothing else. The keys of {@code readings} are the visited
 * rooms. {@code scanned} is true for rooms found flooded. {@code knownHazards} holds only entered or scanned hazards until the game ends, then all of them.
 * The seed is deliberately absent because it would give away the layout.
 */
public record PlayerView(GameConfig config, StationMap map, Set<Integer> cores, Set<Integer> collected,
                         Set<Integer> braced, Map<Integer, Percepts> readings, Map<Integer, Integer> pings,
                         Map<Integer, Boolean> scanned,
                         Map<Integer, Hazard> knownHazards, int position, int power, int actions, Status status) {

    static PlayerView of(GameState s) {
        SortedMap<Integer, Hazard> known = new TreeMap<>(s.station.hazards());
        if (s.status == Status.ACTIVE) known.keySet().removeIf(r -> !s.readings.containsKey(r) && !s.scanned.containsKey(r));
        return new PlayerView(s.config, s.station.map(), s.station.cores(),
                Collections.unmodifiableSet(new TreeSet<>(s.collected)),
                Collections.unmodifiableSet(new TreeSet<>(s.braced)),
                Collections.unmodifiableMap(new TreeMap<>(s.readings)),
                Collections.unmodifiableMap(new TreeMap<>(s.pings)),
                Collections.unmodifiableMap(new TreeMap<>(s.scanned)),
                Collections.unmodifiableMap(known), s.position, s.power, s.actions, s.status);
    }
}
