package com.blackwater.web;

class GameNotFoundException extends RuntimeException {
    GameNotFoundException() {
        super("No such game. It may have expired.");
    }
}
