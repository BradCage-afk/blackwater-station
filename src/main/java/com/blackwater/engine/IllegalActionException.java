package com.blackwater.engine;

/** The action breaks the rules. The game state is unchanged. */
public class IllegalActionException extends RuntimeException {
    public IllegalActionException(String message) {
        super(message);
    }
}
