package com.blackwater.engine;

public sealed interface Action {
    record Move(int room) implements Action {}
    record Ping() implements Action {}
    record Scan(int room) implements Action {}
    record Brace(int room) implements Action {}
}
