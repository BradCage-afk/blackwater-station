package com.blackwater.web;

import com.blackwater.engine.*;
import java.util.*;
import java.util.stream.Collectors;

/** Turns game facts into sentences. */
final class Wording {
    private Wording() {}

    static String capital(String word) {
        return word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
    }

    static String room(StationMap map, int id) {
        return id == StationMap.AIRLOCK ? "Airlock" : "Room " + map.rooms().get(id).label();
    }

    static String hazard(Hazard hazard) {
        return switch (hazard) {
            case BREACH -> "hull breach";
            case LIVE_CABLE -> "live cable";
            case UNSTABLE_CHAMBER -> "unstable chamber";
            case FLOODED -> "flooded chamber";
        };
    }

    private static String aHazard(Hazard hazard) {
        return (hazard == Hazard.UNSTABLE_CHAMBER ? "an " : "a ") + hazard(hazard);
    }

    static List<String> felt(Percepts p) {
        List<String> felt = new ArrayList<>();
        if (p.pressure()) felt.add("pressure");
        if (p.electricStatic()) felt.add("static");
        if (p.vibration()) felt.add("vibration");
        return felt;
    }

    static String reading(Percepts p) {
        if (p.count() != null) return p.count() + " flooded next door";
        return felt(p).isEmpty() ? "quiet" : String.join(", ", felt(p));
    }

    static String journal(PlayerView before, PlayerView after, Action action) {
        return switch (action) {
            case Action.Ping() -> {
                int n = after.pings().get(after.position());
                yield "%s: sonar counts %d hazard%s within %d corridors.".formatted(
                        room(after.map(), after.position()), n, n == 1 ? "" : "s", after.config().pingRange());
            }
            case Action.Scan(int id) -> room(after.map(), id) + (after.scanned().get(id) ? ": scanned. It is flooded." : ": scanned. It is safe.");
            case Action.Brace(int id) -> room(after.map(), id) + ": braced. It is safe to enter.";
            case Action.Move(int id) -> room(after.map(), id) + ": " + reading(after.readings().get(id)) + "."
                    + (after.collected().size() > before.collected().size() ? " Core recovered." : "")
                    + (after.braced().contains(id) && after.knownHazards().containsKey(id)
                            ? " The brace holds back " + aHazard(after.knownHazards().get(id)) + "." : "");
        };
    }

    /** What each reading here means. It never names a room: working that out is the game. */
    static List<String> senses(PlayerView v) {
        Percepts here = v.readings().get(v.position());
        if (here.count() != null) {
            return List.of(switch (here.count()) {
                case 0 -> "0: every connected room is safe.";
                case 1 -> "1: one connected room is flooded.";
                default -> here.count() + ": " + here.count() + " connected rooms are flooded.";
            });
        }
        List<String> lines = new ArrayList<>();
        if (here.pressure()) lines.add("Pressure: hull breach next door.");
        if (here.electricStatic()) lines.add("Static: live cable next door.");
        if (here.vibration()) lines.add("Vibration: unstable chamber next door.");
        return lines.isEmpty() ? List.of("Quiet: every connected room is safe to enter.") : lines;
    }

    static String goal(PlayerView v) {
        int left = v.cores().size() - v.collected().size();
        return left == 0 ? "All cores aboard. Return to the airlock."
                : "Collect " + left + " more core" + (left == 1 ? "" : "s") + ", then get back.";
    }

    static String endTitle(PlayerView v) {
        return switch (v.status()) {
            case ESCAPED -> "All cores out";
            case DESTROYED -> "Drone lost";
            default -> "Out of power";
        };
    }

    static String endCause(PlayerView v) {
        return switch (v.status()) {
            case ESCAPED -> "The drone is back in the airlock with every core aboard.";
            case DESTROYED -> room(v.map(), v.position()) + " held " + aHazard(v.knownHazards().get(v.position())) + ".";
            default -> "The drone went dark in " + v.map().name(v.position()) + ".";
        };
    }

    static String rival(PlayerView mine, PlayerView ai, boolean helped) {
        boolean aiWon = ai.status() == Status.ESCAPED;
        String result = aiWon ? "finished with " + ai.power() + " power" : "did not make it out";
        if (helped) return "Alone, the AI " + result + ". Play a run without its help to race it.";
        if (mine.status() != Status.ESCAPED) return "The AI " + result + (aiWon ? " on this station." : " either.");
        String you = "You finished with " + mine.power() + " power. The AI " + result + ". ";
        if (!aiWon || mine.power() > ai.power()) return you + "You beat the AI!";
        return you + (mine.power() == ai.power() ? "A tie!" : "The AI wins this one.");
    }
}
