package com.blackwater.agent;

import com.blackwater.engine.Action;

/** {@code winChance} is a lower bound: the chance that the agent's current plan succeeds. */
public record Decision(Action action, String explanation, double winChance) {}
