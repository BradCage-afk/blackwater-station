package com.blackwater.web;

import com.blackwater.agent.*;
import com.blackwater.engine.Action;

/** One AI action and the state after it. {@code belief} is null once the game has ended. */
public record AgentStepResponse(String action, Integer room, String explanation, double winChance,
                                GameResponse game, BeliefMap belief) {
    static AgentStepResponse of(Decision d, GameResponse game, BeliefMap belief) {
        return switch (d.action()) {
            case Action.Move(int room) -> new AgentStepResponse("move", room, d.explanation(), d.winChance(), game, belief);
            case Action.Brace(int room) -> new AgentStepResponse("brace", room, d.explanation(), d.winChance(), game, belief);
            case Action.Scan(int room) -> new AgentStepResponse("scan", room, d.explanation(), d.winChance(), game, belief);
            case Action.Ping() -> new AgentStepResponse("ping", null, d.explanation(), d.winChance(), game, belief);
        };
    }
}
