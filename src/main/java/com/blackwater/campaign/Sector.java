package com.blackwater.campaign;

import com.blackwater.engine.*;

/** A chapter of the campaign. Each has its own rules, colour and six levels of rising difficulty. */
public enum Sector {
    SHALLOWS(1, "Shallows", "One core, a few flooded rooms. Learn to read the numbers.",
            new GameConfig(15, 3, 1, 2, 5, 1, 4, 2, Ruleset.NORMAL, 2, 1, 6, true)),
    PUMPS(2, "Pumps", "Two cores and more water. Scans start to matter.",
            new GameConfig(16, 3, 1, 2, 5, 2, 5, 2, Ruleset.NORMAL, 2, 1, 8, true)),
    DEEP(3, "Deep", "Full stations: three cores, six flooded rooms, tight power.",
            new GameConfig(17, 3, 1, 2, 5, 3, 6, 2, Ruleset.NORMAL, 2, 2, 10, true)),
    GRID(4, "Grid", "Three kinds of hazard. Read pressure, static and vibration.",
            GameConfig.expert()),
    ABYSS(5, "Abyss", "Expert rules with barely enough power. One mistake ends it.",
            new GameConfig(17, 2, 1, 2, 5, 3, 2, 2, Ruleset.EXPERT, 2, 2, 11, true));

    public static final int LEVELS_EACH = 6;

    private final int number;
    private final String title;
    private final String blurb;
    private final GameConfig config;

    Sector(int number, String title, String blurb, GameConfig config) {
        this.number = number;
        this.title = title;
        this.blurb = blurb;
        this.config = config;
    }

    public int number() { return number; }
    public String title() { return title; }
    public String blurb() { return blurb; }
    public GameConfig config() { return config; }

    public static Sector of(int number) {
        for (Sector s : values()) if (s.number == number) return s;
        throw new IllegalArgumentException("no sector " + number);
    }
}
