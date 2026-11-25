package com.blackwater.engine;

/**
 * Tunable rules. {@code powerReserve} is how much power must be left after the cheapest
 * hazard-free tour, so every station can be completed with room for mistakes and pings.
 */
public record GameConfig(int power, int powerReserve, int moveCost, int pingCost, int braceCost,
                         int coreCount, int hazardsPerType, int pingRange, Ruleset rules, int scanCost,
                         int hiddenCores, int minTour, boolean blockShortest) {
    public GameConfig {
        if (power < 1 || powerReserve < 0 || powerReserve >= power) {
            throw new IllegalArgumentException("power must be positive and larger than the reserve");
        }
        if (moveCost < 1 || pingCost < 1 || braceCost < 1 || scanCost < 1 || pingRange < 1) {
            throw new IllegalArgumentException("action costs and ping range must be positive");
        }
        if (coreCount < 1 || hazardsPerType < 1
                || coreCount + hazardsPerType * rules.hazards().size() > 12) {
            throw new IllegalArgumentException("cores and hazards must fit in the 12 outer rooms");
        }
    }

    /** Without the extra station rules, for hand-made stations. */
    public GameConfig(int power, int powerReserve, int moveCost, int pingCost, int braceCost, int coreCount,
                      int hazardsPerType, int pingRange, Ruleset rules, int scanCost) {
        this(power, powerReserve, moveCost, pingCost, braceCost, coreCount, hazardsPerType, pingRange, rules, scanCost,
                0, 0, false);
    }

    /** Expert rules with the usual scan cost, which they do not use. */
    public GameConfig(int power, int powerReserve, int moveCost, int pingCost, int braceCost,
                      int coreCount, int hazardsPerType, int pingRange) {
        this(power, powerReserve, moveCost, pingCost, braceCost, coreCount, hazardsPerType, pingRange, Ruleset.EXPERT, 2);
    }

    public static GameConfig of(Ruleset rules) {
        return rules == Ruleset.NORMAL ? normal() : expert();
    }

    public static GameConfig normal() {
        return new GameConfig(17, 3, 1, 2, 5, 3, 6, 2, Ruleset.NORMAL, 2, 2, 10, true);
    }

    public static GameConfig expert() {
        return new GameConfig(18, 3, 1, 2, 5, 3, 2, 2, Ruleset.EXPERT, 2, 2, 10, true);
    }
}
