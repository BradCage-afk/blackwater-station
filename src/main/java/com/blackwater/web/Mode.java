package com.blackwater.web;

import com.blackwater.engine.*;
import java.util.*;

/** What clicking a room does. */
enum Mode {
    MOVE, SCAN, BRACE, MARK;

    static Mode of(String name) {
        return Arrays.stream(values()).filter(m -> m.path().equals(name)).findFirst().orElse(MOVE);
    }

    String path() {
        return name().toLowerCase(Locale.ROOT);
    }

    boolean belongsTo(Ruleset rules) {
        return this == MOVE || (this == SCAN) == (rules == Ruleset.NORMAL);
    }

    boolean allows(PlayerView v, Set<Integer> safe, int room) {
        if (v.status() != Status.ACTIVE) return false;
        boolean adjacent = v.map().neighbours(v.position()).contains(room);
        boolean unknown = !v.readings().containsKey(room) && !safe.contains(room) && !v.braced().contains(room)
                && !v.scanned().containsKey(room);
        return switch (this) {
            case MOVE -> adjacent && v.power() >= v.config().moveCost() && !v.scanned().getOrDefault(room, false);
            case SCAN -> adjacent && unknown && v.power() >= v.config().scanCost();
            case BRACE -> adjacent && unknown && v.power() >= v.config().braceCost();
            case MARK -> unknown;
        };
    }
}
