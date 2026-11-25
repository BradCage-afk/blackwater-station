package com.blackwater.engine;

import java.util.List;

/** NORMAL: one hazard, number clues, Move and Scan. EXPERT: three hazards, typed clues, Move, Ping and Brace. */
public enum Ruleset {
    NORMAL(List.of(Hazard.FLOODED)),
    EXPERT(List.of(Hazard.BREACH, Hazard.LIVE_CABLE, Hazard.UNSTABLE_CHAMBER));

    private final List<Hazard> hazards;

    Ruleset(List<Hazard> hazards) {
        this.hazards = hazards;
    }

    public List<Hazard> hazards() {
        return hazards;
    }
}
