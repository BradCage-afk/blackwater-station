package com.blackwater.agent;

import com.blackwater.engine.PlayerView;

/** Chooses an action from what a player can see. It never receives GameState or Station. */
public interface Agent {
    Decision decide(PlayerView view);
}
