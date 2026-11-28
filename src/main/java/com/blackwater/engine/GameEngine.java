package com.blackwater.engine;

/** Applies the rules. Validates fully before changing anything. */
public final class GameEngine {
    private final StationGenerator generator = new StationGenerator();

    public GameState newGame(GameConfig config, long seed) {
        return new GameState(config, generator.generate(config, seed));
    }

    /** A hand-made station, such as a tutorial level. */
    public GameState newGame(GameConfig config, Station station) {
        return new GameState(config, station);
    }

    public PlayerView view(GameState state) {
        return PlayerView.of(state);
    }

    public PlayerView apply(GameState state, Action action) {
        require(state.status == Status.ACTIVE, "The game is over.");
        switch (action) {
            case Action.Move move -> move(state, move.room());
            case Action.Ping ping -> ping(state);
            case Action.Scan scan -> scan(state, scan.room());
            case Action.Brace brace -> brace(state, brace.room());
        }
        state.actions++;
        if (state.status == Status.ACTIVE && state.power == 0) state.status = Status.OUT_OF_POWER;
        return view(state);
    }

    private void move(GameState s, int room) {
        requireAdjacent(s, room);
        require(!s.scanned.getOrDefault(room, false), "Your scan showed that room is flooded.");
        spend(s, s.config.moveCost());
        s.position = room;
        s.readings.put(room, s.station.perceptsAt(room));
        if (s.station.hazards().containsKey(room) && !s.braced.contains(room)) {
            s.status = Status.DESTROYED;
            return;
        }
        if (s.station.cores().contains(room)) s.collected.add(room);
        if (room == StationMap.AIRLOCK && s.collected.equals(s.station.cores())) s.status = Status.ESCAPED;
    }

    private void scan(GameState s, int room) {
        requireRules(s, Ruleset.NORMAL);
        requireAdjacent(s, room);
        requireUnknown(s, room);
        require(!s.scanned.containsKey(room), "You have already scanned that room.");
        spend(s, s.config.scanCost());
        s.scanned.put(room, s.station.hazards().containsKey(room));
    }

    private void ping(GameState s) {
        requireRules(s, Ruleset.EXPERT);
        require(!s.pings.containsKey(s.position), "You have already pinged from this room.");
        spend(s, s.config.pingCost());
        s.pings.put(s.position, s.station.hazardsWithin(s.position, s.config.pingRange()));
    }

    private void brace(GameState s, int room) {
        requireRules(s, Ruleset.EXPERT);
        requireAdjacent(s, room);
        require(!s.braced.contains(room), "That room is already braced.");
        requireUnknown(s, room);
        spend(s, s.config.braceCost());
        s.braced.add(room);
    }

    private void requireUnknown(GameState s, int room) {
        require(!s.readings.containsKey(room), "You have already entered that room.");
        require(!StationRules.knownSafe(s.station.map(), s.station.cores()).contains(room),
                "That room is already known to be safe.");
    }

    private void requireRules(GameState s, Ruleset rules) {
        require(s.config.rules() == rules, "That action is not part of this mode.");
    }

    private void requireAdjacent(GameState s, int room) {
        require(s.station.map().contains(room), "No such room: " + room + ".");
        require(s.station.map().neighbours(s.position).contains(room), "You are not next to " + s.station.map().name(room) + ".");
    }

    private void spend(GameState s, int cost) {
        require(s.power >= cost, "Not enough power: this costs " + cost + ".");
        s.power -= cost;
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new IllegalActionException(message);
    }
}
