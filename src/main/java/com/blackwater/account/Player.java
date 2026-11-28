package com.blackwater.account;

/** A signed-up player. Only the nickname is ever shown to others. */
public record Player(long id, String nickname) implements java.io.Serializable {}
