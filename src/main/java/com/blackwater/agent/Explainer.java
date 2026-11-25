package com.blackwater.agent;

import com.blackwater.engine.*;
import java.util.*;

/** Says in one or two sentences why an action was chosen. */
final class Explainer {
    private Explainer() {}

    static String explain(PlayerView view, Action action, double chance, double power, List<Layout> layouts) {
        String reason = switch (action) {
            case Action.Move(int room) -> move(view, room, layouts);
            case Action.Ping() -> "Pinging from " + name(view, view.position()) + ": " + count(layouts.size())
                    + " still fit the clues, and the count should narrow them down.";
            case Action.Scan(int room) -> name(view, room, true) + " is flooded in " + percent(risk(room, layouts)) + " of the "
                    + count(layouts.size()) + " that fit the clues, so I scan it before deciding.";
            case Action.Brace(int room) -> name(view, room, true) + " holds a hazard in " + percent(risk(room, layouts)) + " of the "
                    + count(layouts.size()) + " that fit the clues, so I brace it.";
        };
        return reason + " " + outlook(chance, power);
    }

    private static String move(PlayerView view, int room, List<Layout> layouts) {
        String name = name(view, room, true);
        if (room == StationMap.AIRLOCK && view.collected().equals(view.cores())) return "All cores are aboard, so I return to the airlock.";
        if (view.readings().containsKey(room)) return name + " is already explored, so it is safe to cross.";
        if (view.cores().contains(room)) return name + " holds a core, and core rooms are never hazardous.";
        if (view.scanned().containsKey(room)) return "My scan showed " + name(view, room) + " is safe.";
        if (view.braced().contains(room)) return name + " is braced, so it is safe to enter.";
        if (view.map().neighbours(StationMap.AIRLOCK).contains(room)) return name + " is next to the airlock, so it is always safe.";
        double risk = risk(room, layouts);
        if (risk > 0) return name + " is a " + percent(risk) + " risk, and no safer choice gives a better chance.";
        for (int n : view.map().neighbours(room)) {
            if (view.readings().containsKey(n) && view.readings().get(n).quiet()) {
                return name + " is 0% risk: " + name(view, n)
                        + (view.config().rules() == Ruleset.NORMAL ? " shows 0." : " showed no pressure, static or vibration.");
            }
        }
        return name + " is 0% risk: it is clear in " + (layouts.size() == 1 ? "the only layout that fits"
                : "all " + count(layouts.size()) + " that fit") + " the clues.";
    }

    private static String outlook(double chance, double power) {
        if (chance > 1 - 1e-9) return "My plan needs no luck and should finish with about " + Math.round(power) + " power left.";
        if (chance < 1e-9) return "I can no longer find a plan that finishes.";
        return "My plan has at least " + percent(chance) + " odds of finishing.";
    }

    private static double risk(int room, List<Layout> layouts) {
        return layouts.stream().filter(l -> (l.all() >> room & 1) == 1).count() / (double) layouts.size();
    }

    private static String percent(double p) {
        long rounded = Math.round(p * 100);
        if (p < 1 && rounded == 100) return "over 99%";
        if (p > 0 && rounded == 0) return "under 1%";
        return rounded + "%";
    }

    private static String count(int layouts) {
        return String.format(Locale.ROOT, "%,d layout%s", layouts, layouts == 1 ? "" : "s");
    }

    private static String name(PlayerView view, int room) {
        return view.map().name(room);
    }

    private static String name(PlayerView view, int room, boolean start) {
        String name = name(view, room);
        return start ? Character.toUpperCase(name.charAt(0)) + name.substring(1) : name;
    }
}
