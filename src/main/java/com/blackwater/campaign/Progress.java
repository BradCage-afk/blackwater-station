package com.blackwater.campaign;

import java.io.Serializable;
import java.util.*;

/** A player's best result on each level, and which levels that unlocks. */
public final class Progress implements Serializable {
    public record Best(int stars, long millis, int power) implements Serializable {
        /** Keeps the better of each measure, so a fast run and a thrifty run both count. */
        Best merge(Best other) {
            return new Best(Math.max(stars, other.stars), Math.min(millis, other.millis), Math.max(power, other.power));
        }
    }

    private final Map<String, Best> best = new HashMap<>();

    public Optional<Best> best(Level level) {
        return Optional.ofNullable(best.get(level.id()));
    }

    public Map<String, Best> all() {
        return Collections.unmodifiableMap(best);
    }

    /** Records a cleared level. Losses are not stored. Returns true if anything improved. */
    public boolean record(String levelId, Best result) {
        Best old = best.get(levelId);
        Best merged = old == null ? result : old.merge(result);
        best.put(levelId, merged);
        return !merged.equals(old);
    }

    public boolean cleared(Level level) {
        return best.containsKey(level.id());
    }

    /** The first level is always open; every other one opens when the one before it is cleared. */
    public boolean unlocked(Level level) {
        return Levels.previous(level).map(this::cleared).orElse(true);
    }

    public int stars() {
        return best.values().stream().mapToInt(Best::stars).sum();
    }

    public int stars(Sector sector) {
        return Levels.of(sector).stream().mapToInt(l -> best(l).map(Best::stars).orElse(0)).sum();
    }

    /** The first unlocked level not yet cleared, or the last level once everything is done. */
    public Level current() {
        return Levels.all().stream().filter(l -> unlocked(l) && !cleared(l)).findFirst()
                .orElse(Levels.all().get(Levels.all().size() - 1));
    }
}
