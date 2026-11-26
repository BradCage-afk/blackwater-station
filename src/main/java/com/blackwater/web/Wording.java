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

    /** Why the run ended, in a few short sentences: what happened, what warned you, and what would have helped. */
    static List<String> endCause(PlayerView v, Double lossRisk) {
        return switch (v.status()) {
            case ESCAPED -> List.of("The drone is back in the airlock with every core aboard.");
            case DESTROYED -> lost(v, lossRisk);
            default -> dark(v);
        };
    }

    private static List<String> lost(PlayerView v, Double risk) {
        int here = v.position();
        Hazard hazard = v.knownHazards().get(here);
        String name = v.map().rooms().get(here).label();
        List<String> lines = new ArrayList<>();
        lines.add(switch (hazard) {
            case BREACH -> name + " had a hull breach. Water flooded in and the drone went under.";
            case LIVE_CABLE -> name + " had a live cable. The drone touched it and shorted out.";
            case UNSTABLE_CHAMBER -> name + " was an unstable chamber. Its ceiling came down on the drone.";
            case FLOODED -> name + " was flooded, and the drone sank.";
        });
        lines.add(warnings(v, here, hazard));
        boolean normal = v.config().rules() == Ruleset.NORMAL;
        String check = normal ? "Scanning it first (" + v.config().scanCost() + " power) would have shown the water."
                : "Bracing it first (" + v.config().braceCost() + " power) would have let the drone pass safely.";
        if (risk == null) {
            lines.add(check);
        } else if (risk > 1 - 1e-9) {
            lines.add("In every station layout that fits your clues, " + name + " was deadly. " + (normal ? "Going around it was the only safe choice."
                    : "Going around it, or bracing it first (" + v.config().braceCost() + " power), would have kept the drone safe."));
        } else {
            lines.add("From the clues you had, it was " + odds(risk) + " risk. " + check);
        }
        return lines;
    }

    /** Which of the rooms you visited next to the deadly one had warned about it. */
    private static String warnings(PlayerView v, int room, Hazard hazard) {
        List<String> warned = new ArrayList<>();
        List<String> counts = new ArrayList<>();
        for (int n : v.map().neighbours(room)) {
            Percepts p = v.readings().get(n);
            if (p == null || n == room) continue;
            boolean felt = switch (hazard) {
                case BREACH -> p.pressure();
                case LIVE_CABLE -> p.electricStatic();
                case UNSTABLE_CHAMBER -> p.vibration();
                case FLOODED -> p.count() != null && p.count() > 0;
            };
            if (felt) {
                warned.add(v.map().rooms().get(n).label());
                if (p.count() != null) counts.add(String.valueOf(p.count()));
            }
        }
        String sign = switch (hazard) {
            case BREACH -> "pressure";
            case LIVE_CABLE -> "static";
            case UNSTABLE_CHAMBER -> "vibration";
            case FLOODED -> "";
        };
        if (warned.isEmpty()) return "No room you had visited next to it gave a warning, so it was a blind step.";
        String where = (warned.size() == 1 ? "Room " : "Rooms ") + joined(warned);
        if (hazard == Hazard.FLOODED) {
            return where + " showed " + joined(counts) + ", warning of flooding next door.";
        }
        return where + " had " + sign + ", warning of " + aHazard(hazard) + " next door.";
    }

    /** "a", "a and b", "a, b and c". */
    private static String joined(List<String> items) {
        if (items.size() == 1) return items.get(0);
        return String.join(", ", items.subList(0, items.size() - 1)) + " and " + items.get(items.size() - 1);
    }

    private static String odds(double risk) {
        long percent = Math.round(risk * 100);
        if (percent >= 100) return "a more than 99%";
        if (percent <= 0) return "a less than 1%";
        return (percent == 8 || percent == 11 || percent == 18 || (percent >= 80 && percent < 90) ? "an " : "a ") + percent + "%";
    }

    private static List<String> dark(PlayerView v) {
        GameConfig c = v.config();
        int left = v.cores().size() - v.collected().size();
        String where = v.position() == StationMap.AIRLOCK ? "in the airlock" : "in room " + v.map().rooms().get(v.position()).label();
        String carried = left == 0 ? " with every core aboard, short of the airlock." : " with " + left + " core" + (left == 1 ? "" : "s") + " still to collect.";
        List<String> spent = new ArrayList<>();
        int moves = v.actions() - v.braced().size() - v.pings().size() - v.scanned().size();
        spent.add(moves + " on moves");
        if (!v.scanned().isEmpty()) spent.add(v.scanned().size() * c.scanCost() + " on scans");
        if (!v.pings().isEmpty()) spent.add(v.pings().size() * c.pingCost() + " on pings");
        if (!v.braced().isEmpty()) spent.add(v.braced().size() * c.braceCost() + " on braces");
        String advice = spent.size() > 1 ? "Checks pay off only when the clues cannot decide, so save them for real guesses."
                : "Every move costs 1, so plan a loop through the cores that ends at the airlock.";
        return List.of("The drone ran out of power " + where + carried, "You spent " + String.join(", ", spent) + ". " + advice);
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
