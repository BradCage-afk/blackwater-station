package com.blackwater.engine;

import java.util.SortedSet;

/** A room on the public blueprint. Coordinates are on a 0-1000 square, for drawing. */
public record Room(int id, int x, int y, SortedSet<Integer> neighbours) {
    /** Where the room is on a 4 by 4 grid: column letter, then row number, such as B3. */
    public String label() {
        return id == StationMap.AIRLOCK ? "Airlock" : "" + (char) ('A' + Math.min(3, x / 250)) + (1 + Math.min(3, y / 250));
    }
}
