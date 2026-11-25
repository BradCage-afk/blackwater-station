package com.blackwater.agent;

import com.blackwater.agent.Planner.*;
import com.blackwater.engine.*;
import java.util.*;

/**
 * Lists every layout that fits the clues, then looks one action ahead: for each action and each
 * thing it might learn, how good is the best plan? Win chance comes first, power left second.
 * New information never invalidates the current plan, so a plan that needs no luck is never lost.
 */
public final class LogicAgent implements Agent {
    private static final double EPSILON = 1e-9;

    private record Option(Action action, double chance, double power) {
        boolean betterThan(Option other) {
            if (other == null || chance > other.chance + EPSILON) return true;
            return chance > other.chance - EPSILON && power > other.power + EPSILON;
        }
    }

    @Override
    public Decision decide(PlayerView view) {
        if (view.status() != Status.ACTIVE) throw new IllegalArgumentException("the game is over");
        List<Layout> layouts = Layouts.consistentWith(view);
        Planner planner = new Planner(view);
        int open = Layouts.mask(StationRules.knownSafe(view.map(), view.cores()))
                | Layouts.mask(view.readings().keySet()) | Layouts.mask(view.braced());
        for (var scan : view.scanned().entrySet()) if (!scan.getValue()) open |= 1 << scan.getKey();
        int cores = Layouts.mask(view.cores()) & ~Layouts.mask(view.collected());
        Position at = new Position(view.position(), view.power(), cores, open);
        Option best = null;
        for (Action action : actions(view, at, layouts)) {
            Option option = evaluate(view, at, action, layouts, planner);
            if (option.betterThan(best)) best = option;
        }
        if (best == null) throw new IllegalStateException("no legal action");
        String why = Explainer.explain(view, best.action, best.chance, best.power, layouts);
        return new Decision(best.action, why, best.chance);
    }

    private static List<Action> actions(PlayerView view, Position at, List<Layout> layouts) {
        GameConfig c = view.config();
        List<Action> moves = new ArrayList<>();
        List<Action> preparations = new ArrayList<>();
        for (int room : view.map().neighbours(at.room())) {
            int bit = 1 << room;
            long hazardous = layouts.stream().filter(l -> (l.all() & bit) != 0).count();
            boolean opened = (at.open() & bit) != 0;
            if (at.power() >= c.moveCost() && (opened || hazardous < layouts.size())) moves.add(new Action.Move(room));
            if (opened) continue;
            if (c.rules() == Ruleset.EXPERT) {
                if (hazardous > 0 && at.power() >= c.braceCost()) preparations.add(new Action.Brace(room));
            } else if (hazardous > 0 && hazardous < layouts.size() && at.power() >= c.scanCost()) {
                preparations.add(new Action.Scan(room));
            }
        }
        if (c.rules() == Ruleset.EXPERT && !view.pings().containsKey(at.room()) && at.power() >= c.pingCost()) moves.add(new Action.Ping());
        moves.addAll(preparations);
        return moves;
    }

    private static Option evaluate(PlayerView view, Position at, Action action, List<Layout> layouts, Planner planner) {
        Map<Integer, List<Layout>> outcomes = new TreeMap<>();
        Position next;
        switch (action) {
            case Action.Move(int room) -> {
                int bit = 1 << room;
                next = new Position(room, at.power() - view.config().moveCost(), at.cores() & ~bit, at.open() | bit);
                if (room == StationMap.AIRLOCK && next.cores() == 0) return new Option(action, 1, next.power());
                boolean opened = (at.open() & bit) != 0;
                int around = Layouts.mask(view.map().neighbours(room));
                for (Layout l : layouts) {
                    if (!opened && (l.all() & bit) != 0) continue;
                    outcomes.computeIfAbsent(l.reading(around) | l.reading(bit) << 8, k -> new ArrayList<>()).add(l);
                }
            }
            case Action.Ping() -> {
                next = new Position(at.room(), at.power() - view.config().pingCost(), at.cores(), at.open());
                int near = Layouts.within(view.map(), at.room(), view.config().pingRange());
                for (Layout l : layouts) {
                    outcomes.computeIfAbsent(Integer.bitCount(l.all() & near), k -> new ArrayList<>()).add(l);
                }
            }
            case Action.Scan(int room) -> {
                // Only a room proven clear counts as open, and the planner sees that from the layouts.
                next = new Position(at.room(), at.power() - view.config().scanCost(), at.cores(), at.open());
                for (Layout l : layouts) {
                    outcomes.computeIfAbsent(l.all() >> room & 1, k -> new ArrayList<>()).add(l);
                }
            }
            case Action.Brace(int room) -> {
                next = new Position(at.room(), at.power() - view.config().braceCost(), at.cores(), at.open() | 1 << room);
                outcomes.put(0, layouts);
            }
        }
        double chance = 0;
        double power = 0;
        for (List<Layout> outcome : outcomes.values()) {
            double weight = (double) outcome.size() / layouts.size();
            Value value = planner.best(next, outcome);
            chance += weight * value.chance();
            power += weight * value.chance() * value.powerLeft();
        }
        return new Option(action, chance, power);
    }
}
