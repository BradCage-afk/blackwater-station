package com.blackwater.engine;

/**
 * Readings in a room. Expert: whether each hazard type is adjacent (count is null).
 * Normal: how many adjacent rooms are flooded (the flags are false).
 */
public record Percepts(boolean pressure, boolean electricStatic, boolean vibration, Integer count) {
    public Percepts(boolean pressure, boolean electricStatic, boolean vibration) {
        this(pressure, electricStatic, vibration, null);
    }

    /** No hazards next door. */
    public boolean quiet() {
        return !pressure && !electricStatic && !vibration && (count == null || count == 0);
    }
}
