package com.blackwater.web;

import com.blackwater.agent.*;
import com.blackwater.campaign.Level;
import com.blackwater.engine.*;
import java.security.SecureRandom;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
class GameService {
    /** Largest integer JavaScript can hold exactly. */
    static final long MAX_SEED = (1L << 53) - 1;

    private final Map<String, GameSession> games = new ConcurrentHashMap<>();
    private final GameEngine engine = new GameEngine();
    private final Agent agent = new LogicAgent();
    private final SecureRandom random = new SecureRandom();
    private final Clock clock;
    private final Duration idleTimeout;
    private final int maxGames;

    GameService(Clock clock, @Value("${blackwater.games.idle-timeout}") Duration idleTimeout,
                @Value("${blackwater.games.max}") int maxGames) {
        this.clock = clock;
        this.idleTimeout = idleTimeout;
        this.maxGames = maxGames;
    }

    static Ruleset rules(String mode) {
        if (mode == null || mode.isEmpty() || mode.equals("normal")) return Ruleset.NORMAL;
        if (mode.equals("expert")) return Ruleset.EXPERT;
        throw new BadRequestException("mode must be normal or expert.");
    }

    GameResponse create(Long seed) {
        return create(seed, Ruleset.NORMAL);
    }

    synchronized GameResponse create(Long requestedSeed, Ruleset rules) {
        if (requestedSeed != null && (requestedSeed < 0 || requestedSeed > MAX_SEED)) {
            throw new BadRequestException("seed must be between 0 and " + MAX_SEED + ".");
        }
        long seed = requestedSeed != null ? requestedSeed : random.nextLong(MAX_SEED + 1);
        return store(seed, engine.newGame(GameConfig.of(rules), seed), null, null);
    }

    synchronized GameResponse createTutorial(Ruleset rules) {
        Tutorial tutorial = Tutorial.of(rules);
        return store(0, engine.newGame(tutorial.config(), tutorial.station()), tutorial, null);
    }

    synchronized GameResponse createLevel(Level level) {
        return store(level.seed(), engine.newGame(level.sector().config(), level.seed()), null, level);
    }

    private GameResponse store(long seed, GameState state, Tutorial tutorial, Level level) {
        removeIdle();
        if (games.size() >= maxGames) dropStalest();
        if (games.size() >= maxGames) throw new TooManyGamesException();
        String id = UUID.randomUUID().toString();
        GameSession session = new GameSession(id, seed, engine, state, tutorial, level, clock);
        games.put(id, session);
        return session.view();
    }

    GameResponse get(String id) {
        return find(id).view();
    }

    GameResponse apply(String id, Action action) {
        return find(id).apply(action);
    }

    AgentStepResponse agentStep(String id) {
        return find(id).agentStep(agent);
    }

    PageState page(String id) {
        return find(id).page(agent, clock.instant());
    }

    void toggleMark(String id, int room) {
        find(id).toggleMark(room);
    }

    void toggleRiskMap(String id) {
        find(id).toggleRiskMap();
    }

    void autoplay(String id, Autoplay speed) {
        find(id).autoplay(speed);
    }

    /** True if the run exists and is not over. */
    boolean resumable(String id) {
        GameSession session = games.get(id);
        return session != null && !session.idleSince(cutoff()) && session.resumable();
    }

    boolean isCurrent(String id, Integer version) {
        return find(id).isCurrent(version);
    }

    boolean claimResult(String id) {
        return find(id).claimResult();
    }

    void say(String id, String message) {
        find(id).say(message);
    }

    private GameSession find(String id) {
        GameSession session = games.get(id);
        if (session == null || session.idleSince(cutoff())) throw new GameNotFoundException();
        session.touch(clock.instant());
        return session;
    }

    @Scheduled(fixedDelay = 60_000)
    void removeIdle() {
        Instant cutoff = cutoff();
        games.values().removeIf(session -> session.idleSince(cutoff));
    }

    /** When full, makes room by dropping the longest-idle game, but never one used in the last ten minutes. */
    private void dropStalest() {
        Instant cutoff = clock.instant().minus(Duration.ofMinutes(10));
        games.entrySet().stream().filter(e -> e.getValue().idleSince(cutoff))
                .min(Comparator.comparing(e -> e.getValue().lastUsed()))
                .ifPresent(e -> games.remove(e.getKey()));
    }

    int size() {
        return games.size();
    }

    private Instant cutoff() {
        return clock.instant().minus(idleTimeout);
    }
}
