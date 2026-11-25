package com.blackwater.web;

import com.blackwater.engine.*;
import com.fasterxml.jackson.annotation.*;
import java.util.*;

/** What the browser sees. Built only from a PlayerView; the seed is added once the game has ended. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GameResponse(String id, Status status, int position, int power, int actions, GameConfig config,
                           List<Room> rooms, Set<Integer> cores, Set<Integer> knownSafe, Set<Integer> collected, Set<Integer> braced,
                           Map<Integer, Reading> readings, Map<Integer, Integer> pings,
                           Map<Integer, Boolean> scanned,
                           Map<Integer, Hazard> knownHazards, Long seed) {

    /** {@code count} appears in normal games only. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Reading(boolean pressure, @JsonProperty("static") boolean electricStatic, boolean vibration, Integer count) {}

    public static GameResponse of(String id, PlayerView v, long seed) {
        Map<Integer, Reading> readings = new TreeMap<>();
        v.readings().forEach((room, p) ->
                readings.put(room, new Reading(p.pressure(), p.electricStatic(), p.vibration(), p.count())));
        return new GameResponse(id, v.status(), v.position(), v.power(), v.actions(), v.config(),
                v.map().rooms(), v.cores(), StationRules.knownSafe(v.map(), v.cores()), v.collected(), v.braced(), readings, v.pings(), v.scanned(),
                v.knownHazards(), v.status() == Status.ACTIVE ? null : seed);
    }
}
