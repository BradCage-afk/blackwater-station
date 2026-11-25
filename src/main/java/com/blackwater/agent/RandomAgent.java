package com.blackwater.agent;

import com.blackwater.engine.*;
import java.util.*;

/** Baseline: moves to a random adjacent room. */
public final class RandomAgent implements Agent {
    private final Random random;

    public RandomAgent(long seed) {
        random = new Random(seed);
    }

    @Override
    public Decision decide(PlayerView view) {
        List<Integer> near = List.copyOf(view.map().neighbours(view.position()));
        return new Decision(new Action.Move(near.get(random.nextInt(near.size()))), "Picked at random.", 0);
    }
}
