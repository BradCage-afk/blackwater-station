package com.blackwater.web;

import com.blackwater.agent.BeliefMap;
import com.blackwater.campaign.Level;
import com.blackwater.engine.PlayerView;
import java.util.*;

/**
 * Everything the game page shows. Game facts come only from the player's view; seed and rival are
 * null during play. {@code step} is the current tutorial step, {@code lesson} a finished tutorial's summary.
 * {@code lossRisk} is the chance, given the clues at the time, that the room that destroyed the drone was deadly.
 * {@code risks} is null unless the risk map is on, {@code autoplay} null unless the AI is playing.
 */
record PageState(String id, PlayerView view, List<Entry> journal, Set<Integer> marks, String message,
                 String aiReason, Integer aiLayouts, Integer cameFrom, boolean pinged, Long seed,
                 String rival, boolean tutorial, Tutorial.Step step, int stepNumber, int stepCount, String lesson,
                         BeliefMap risks, Autoplay autoplay, int version, Double lossRisk, Run run) {
    /** Timing for every run, and the campaign level if it is one. {@code stars} is set once the run is over. */
    record Run(Level level, long startedAt, long elapsedMillis, boolean over, boolean assisted, Integer stars) {}

    record Entry(String text, int power) {}

    static PageState picture(PlayerView view) {
        return new PageState("", view, List.of(), Set.of(), null, null, null, null, false, null, null, false, null, 0, 0, null, null, null, 0, null, null);
    }
}
