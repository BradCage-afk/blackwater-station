package com.blackwater.engine;

import java.util.*;

/** Mutable state of one game, including hidden hazards. Only GameEngine changes it. Not thread-safe. */
public final class GameState {
    final GameConfig config;
    final Station station;
    final SortedSet<Integer> collected = new TreeSet<>();
    final SortedSet<Integer> braced = new TreeSet<>();
    final SortedMap<Integer, Percepts> readings = new TreeMap<>();
    final SortedMap<Integer, Integer> pings = new TreeMap<>();
    final SortedMap<Integer, Boolean> scanned = new TreeMap<>();
    int position = StationMap.AIRLOCK;
    int power;
    int actions;
    Status status = Status.ACTIVE;

    GameState(GameConfig config, Station station) {
        this.config = config;
        this.station = station;
        this.power = config.power();
        readings.put(position, station.perceptsAt(position));
    }
}
