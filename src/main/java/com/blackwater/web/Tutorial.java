package com.blackwater.web;

import com.blackwater.engine.*;
import java.util.*;

/** A hand-made station with a fixed script. Each step says what just happened and what to do next. */
record Tutorial(GameConfig config, Station station, List<Step> steps, String ending) {
    /** {@code room} is null for actions that need no room. */
    record Step(String happened, String todo, String action, Integer room) {
        boolean matches(String otherAction, Integer otherRoom) {
            return action.equals(otherAction) && Objects.equals(room, otherRoom);
        }
    }

    static Tutorial of(Ruleset rules) {
        return rules == Ruleset.NORMAL ? normal() : expert();
    }

    private static Tutorial normal() {
        StationMap map = map(new int[][]{{500, 860}, {770, 650}, {230, 650}, {230, 350}, {600, 420}, {500, 130}},
                new int[][]{{0, 1}, {0, 2}, {2, 3}, {2, 4}, {1, 4}, {3, 5}, {4, 5}});
        Station station = new Station(map, new TreeSet<>(Set.of(5)), new TreeMap<>(Map.of(4, Hazard.FLOODED)));
        GameConfig config = new GameConfig(12, 2, 1, 2, 5, 1, 1, 2, Ruleset.NORMAL, 2);
        return new Tutorial(config, station, List.of(
                new Step("You are the glowing drone, in the airlock. The diamond is a core. Bring it back here to win. Green ticks mark rooms that are always safe.",
                        "Click room A3 to move there.", "move", 2),
                new Step("Moving cost 1 power. The big number in this room is 1. That means exactly one room connected to it is flooded. It could be room A2 or room C2.",
                        "Find out which. Press Scan, then click room A2.", "scan", 3),
                new Step("Scanning cost 2 power and showed room A2 is safe. So the flooded one must be room C2. You worked that out without scanning it.",
                        "See what a flooded room looks like. Press Scan, then click room C2.", "scan", 4),
                new Step("Red means flooded. Entering a flooded room destroys the drone. You did not need that scan: the number already told you. Saving power is how you win.",
                        "Click room A2 to move there.", "move", 3),
                new Step("The 0 here means every connected room is safe. No scan needed.",
                        "Click room C1 to collect the core.", "move", 5),
                new Step("Core collected: its diamond is now hollow. Walking into a core room picks it up.",
                        "Go home. Click room A2.", "move", 3),
                new Step("Rooms you have visited stay safe, but every step still costs power. At 0 power you lose.",
                        "Click room A3.", "move", 2),
                new Step("One more step.", "Click the airlock to finish.", "move", 0)),
                "That is the whole game: read the number, move where it is safe, and scan only when the numbers cannot tell you. Real stations have 16 rooms, 6 of them flooded, and 3 cores.");
    }

    private static Tutorial expert() {
        StationMap map = map(new int[][]{{500, 860}, {230, 650}, {770, 650}, {330, 400}, {500, 150}, {780, 380}, {840, 130}},
                new int[][]{{0, 1}, {0, 2}, {1, 3}, {3, 4}, {2, 5}, {5, 6}});
        Station station = new Station(map, new TreeSet<>(Set.of(4)), new TreeMap<>(Map.of(
                3, Hazard.LIVE_CABLE, 5, Hazard.BREACH, 6, Hazard.UNSTABLE_CHAMBER)));
        GameConfig config = new GameConfig(16, 2, 1, 2, 5, 1, 1, 2, Ruleset.EXPERT, 2);
        return new Tutorial(config, station, List.of(
                new Step("Expert has three kinds of hazard: hull breach, live cable and unstable chamber. Clues tell you which kind is next door, but not how many.",
                        "Press Ping.", "ping", null),
                new Step("Ping cost 2 power. The small 2 beside the airlock means two hazards lie within 2 corridors, of any kind. It does not say where.",
                        "Click room A3 to move there.", "move", 1),
                new Step("The bolt means static: a live cable is in a connected room. Room 3 is the only unknown one, so it must be there.",
                        "Write it down. Press Mark, then click room B2.", "mark", 3),
                new Step("Mark is free. The ? is only a note to yourself.",
                        "The core is behind room B2. Press Brace, then click room B2.", "brace", 3),
                new Step("Brace cost 5 power. The double outline means you can now enter room B2 safely, whatever is inside.",
                        "Click room B2 to move there.", "move", 3),
                new Step("The brace held, and the live cable is now shown. Without it the drone would be gone.",
                        "Click room C1 to collect the core.", "move", 4),
                new Step("Core collected. Static again: bracing does not remove a hazard, so its clue stays.",
                        "Head home. Click room B2.", "move", 3),
                new Step("Braced rooms stay safe.", "Click room A3.", "move", 1),
                new Step("One more step.", "Click the airlock to finish.", "move", 0)),
                "You have used every Expert action. Real stations have 16 rooms, 6 hazards and 3 cores, and a drop symbol means a breach while waves mean an unstable chamber.");
    }

    private static StationMap map(int[][] places, int[][] links) {
        List<Room> rooms = new ArrayList<>();
        for (int id = 0; id < places.length; id++) {
            SortedSet<Integer> neighbours = new TreeSet<>();
            for (int[] link : links) {
                if (link[0] == id) neighbours.add(link[1]);
                if (link[1] == id) neighbours.add(link[0]);
            }
            rooms.add(new Room(id, places[id][0], places[id][1], Collections.unmodifiableSortedSet(neighbours)));
        }
        return new StationMap(rooms);
    }
}
