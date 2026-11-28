package com.blackwater.web;

import com.blackwater.agent.*;
import com.blackwater.campaign.Level;
import com.blackwater.engine.*;
import java.time.Instant;
import java.util.*;

/** One stored game and its page notes. Synchronized, so requests for the same game run one at a time. */
final class GameSession {
    private final String id;
    private final long seed;
    private final GameEngine engine;
    private final GameState state;
    private final Tutorial tutorial;
    private final Level level;
    private final java.time.Clock clock;
    private final Instant started;
    private Instant ended;
    private boolean recorded;
    private final List<PageState.Entry> journal = new ArrayList<>();
    private final Set<Integer> marks = new TreeSet<>();
    private volatile Instant lastUsed;
    private String message;
    private String aiReason;
    private Integer aiLayouts;
    private Integer cameFrom;
    private boolean pinged;
    private int step;
    /** Goes up with every change, so a page can tell whether a click was made on an older copy of it. */
    private int version;
    private boolean aiHelped;
    private boolean riskMap;
    private Double lossRisk;
    private Autoplay autoplay;
    private Instant lastAutoStep = Instant.MIN;
    private String rival;

    GameSession(String id, long seed, GameEngine engine, GameState state, Tutorial tutorial, Level level, java.time.Clock clock) {
        this.id = id;
        this.seed = seed;
        this.engine = engine;
        this.state = state;
        this.tutorial = tutorial;
        this.level = level;
        this.clock = clock;
        this.started = clock.instant();
        this.lastUsed = started;
        journal.add(new PageState.Entry("Start. The rooms next to the airlock and the core rooms are always safe.", 0));
    }

    synchronized GameResponse view() {
        return GameResponse.of(id, engine.view(state), seed);
    }

    synchronized GameResponse apply(Action action) {
        PlayerView after = perform(action, "");
        autoplay = null;
        aiReason = null;
        aiLayouts = null;
        return GameResponse.of(id, after, seed);
    }

    /** Deciding and acting happen under one lock, so the move always fits the state it was chosen for. */
    synchronized AgentStepResponse agentStep(Agent agent) {
        PlayerView before = engine.view(state);
        if (before.status() != Status.ACTIVE) throw new IllegalActionException("The game is over.");
        requireNoTutorial();
        aiHelped = true;
        Decision decision = agent.decide(before);
        PlayerView after = perform(decision.action(), "AI: ");
        BeliefMap belief = after.status() == Status.ACTIVE ? BeliefMap.of(after) : null;
        aiReason = decision.explanation();
        aiLayouts = belief == null ? null : belief.layouts();
        return AgentStepResponse.of(decision, GameResponse.of(id, after, seed), belief);
    }

    synchronized void toggleRiskMap() {
        requireNoTutorial();
        riskMap = !riskMap;
        version++;
        if (riskMap && engine.view(state).status() == Status.ACTIVE) aiHelped = true;
    }

    /** Null pauses. The first step happens the next time the page is shown. */
    synchronized void autoplay(Autoplay speed) {
        requireNoTutorial();
        autoplay = engine.view(state).status() == Status.ACTIVE ? speed : null;
        version++;
        lastAutoStep = Instant.MIN;
    }

    private void requireNoTutorial() {
        if (tutorial != null) throw new IllegalActionException("The AI is off during the tutorial.");
    }

    /** Takes a step only if enough time has passed, so reloading the page cannot rush the AI. */
    private void autoStep(Agent agent, Instant now) {
        if (autoplay == null || now.isBefore(lastAutoStep.plus(autoplay.pause()))) return;
        lastAutoStep = now;
        PlayerView after = engine.view(state);
        if (after.status() == Status.ACTIVE) {
            agentStep(agent);
            after = engine.view(state);
        }
        if (after.status() != Status.ACTIVE) autoplay = null;
    }

    private PlayerView perform(Action action, String prefix) {
        checkTutorial(name(action), target(action));
        PlayerView before = engine.view(state);
        PlayerView after = engine.apply(state, action);
        if (after.status() == Status.DESTROYED && action instanceof Action.Move move) lossRisk = riskOf(before, move.room());
        if (after.status() != Status.ACTIVE && ended == null) ended = Instant.now(clock);
        step++;
        version++;
        journal.add(0, new PageState.Entry(prefix + Wording.journal(before, after, action), before.power() - after.power()));
        marks.removeAll(after.readings().keySet());
        marks.removeAll(after.braced());
        cameFrom = action instanceof Action.Move ? before.position() : null;
        pinged = action instanceof Action.Ping;
        message = null;
        return after;
    }

    synchronized void toggleMark(int room) {
        PlayerView v = engine.view(state);
        if (v.status() != Status.ACTIVE) throw new IllegalActionException("The game is over.");
        if (!v.map().contains(room) || v.readings().containsKey(room) || v.braced().contains(room)
                || StationRules.knownSafe(v.map(), v.cores()).contains(room)) {
            throw new IllegalActionException("Only unknown rooms can be marked.");
        }
        if (v.config().rules() != Ruleset.EXPERT) throw new IllegalActionException("That action is not part of this mode.");
        checkTutorial("mark", room);
        if (!marks.remove(room)) marks.add(room);
        step++;
        version++;
        message = null;
    }

    private void checkTutorial(String action, Integer room) {
        if (tutorial != null && step < tutorial.steps().size() && !tutorial.steps().get(step).matches(action, room)) {
            throw new IllegalActionException("Not yet. " + tutorial.steps().get(step).todo());
        }
    }

    private static String name(Action action) {
        return switch (action) {
            case Action.Move m -> "move";
            case Action.Scan s -> "scan";
            case Action.Brace b -> "brace";
            case Action.Ping p -> "ping";
        };
    }

    private static Integer target(Action action) {
        return switch (action) {
            case Action.Move m -> m.room();
            case Action.Scan s -> s.room();
            case Action.Brace b -> b.room();
            case Action.Ping p -> null;
        };
    }

    /** What the clues said about a room just before the drone entered it; null if they cannot say. */
    private static Double riskOf(PlayerView before, int room) {
        BeliefMap belief = BeliefMap.of(before);
        return belief.layouts() == 0 ? null : belief.rooms().get(room).risk();
    }

    /** How the AI does alone on the same station. Worked out once, after the run has ended. */
    private String rival(PlayerView mine) {
        if (rival != null) return rival;
        GameState fresh = engine.newGame(mine.config(), seed);
        PlayerView ai = engine.view(fresh);
        Agent agent = new LogicAgent();
        while (ai.status() == Status.ACTIVE) ai = engine.apply(fresh, agent.decide(ai).action());
        rival = Wording.rival(mine, ai, aiHelped);
        return rival;
    }

    synchronized void say(String text) {
        message = text;
    }

    /** The page to show. Messages and animations are shown once, so a refresh does not repeat them. */
    synchronized PageState page(Agent agent, Instant now) {
        autoStep(agent, now);
        PlayerView v = engine.view(state);
        boolean over = v.status() != Status.ACTIVE;
        if (over && ended == null) ended = now;
        long elapsed = java.time.Duration.between(started, over ? ended : now).toMillis();
        Integer stars = over && level != null ? level.stars(v.status() == Status.ESCAPED, java.time.Duration.ofMillis(elapsed), v.power(), aiHelped) : null;
        PageState.Run run = new PageState.Run(level, started.toEpochMilli(), elapsed, over, aiHelped, stars);
        Tutorial.Step next = tutorial == null || over ? null : tutorial.steps().get(step);
        PageState page = new PageState(id, v, List.copyOf(journal), Set.copyOf(marks), message, aiReason, aiLayouts,
                cameFrom, pinged, over ? seed : null, over && tutorial == null && level == null ? rival(v) : null,
                tutorial != null, next, step + 1, tutorial == null ? 0 : tutorial.steps().size(),
                over && tutorial != null ? tutorial.ending() : null,
                riskMap && !over ? BeliefMap.of(v) : null, autoplay, version, lossRisk, run);
        message = null;
        cameFrom = null;
        pinged = false;
        return page;
    }

    synchronized boolean resumable() {
        return engine.view(state).status() == Status.ACTIVE;
    }

    /** False if the click came from a page that is out of date, such as a double click or a resubmitted form. */
    synchronized boolean isCurrent(Integer seen) {
        return seen == null || seen == version;
    }

    /** True the first time a finished campaign run asks, so each result is stored once. */
    synchronized boolean claimResult() {
        if (level == null || recorded || engine.view(state).status() == Status.ACTIVE) return false;
        recorded = true;
        return true;
    }

    void touch(Instant now) {
        lastUsed = now;
    }

    Instant lastUsed() {
        return lastUsed;
    }

    boolean idleSince(Instant cutoff) {
        return lastUsed.isBefore(cutoff);
    }
}
