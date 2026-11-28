package com.blackwater.campaign;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** The campaign, read once from levels.csv (made by the grading run; see README). */
public final class Levels {
    private static final List<Level> ALL = load();

    private Levels() {}

    public static List<Level> all() {
        return ALL;
    }

    public static Optional<Level> find(String id) {
        return ALL.stream().filter(l -> l.id().equals(id)).findFirst();
    }

    public static List<Level> of(Sector sector) {
        return ALL.stream().filter(l -> l.sector() == sector).toList();
    }

    /** The level after this one, crossing into the next sector; empty after the last. */
    public static Optional<Level> next(Level level) {
        int i = ALL.indexOf(level);
        return i + 1 < ALL.size() ? Optional.of(ALL.get(i + 1)) : Optional.empty();
    }

    /** The level before this one; empty for the first. */
    public static Optional<Level> previous(Level level) {
        int i = ALL.indexOf(level);
        return i > 0 ? Optional.of(ALL.get(i - 1)) : Optional.empty();
    }

    private static List<Level> load() {
        try (var in = Levels.class.getResourceAsStream("/levels.csv")) {
            if (in == null) throw new IllegalStateException("levels.csv is missing");
            List<Level> levels = new ArrayList<>();
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] f = line.trim().split(",");
                levels.add(new Level(Sector.of(Integer.parseInt(f[0])), Integer.parseInt(f[1]), Long.parseLong(f[2]),
                        Integer.parseInt(f[3]), Integer.parseInt(f[4]), Integer.parseInt(f[5])));
            }
            return List.copyOf(levels);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
