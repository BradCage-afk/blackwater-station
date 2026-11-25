package com.blackwater.web;

class TooManyGamesException extends RuntimeException {
    TooManyGamesException() {
        super("The server is full. Try again later.");
    }
}
