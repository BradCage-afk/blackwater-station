package com.blackwater.account;

import java.util.*;
import java.util.regex.Pattern;

/** Checks a proposed nickname. Returns the problem in words, or empty if it is fine. */
public final class Nicknames {
    private static final Pattern SHAPE = Pattern.compile("[A-Za-z0-9_]{3,16}");
    /** A short list; it only has to stop the obvious ones on a class leaderboard. */
    private static final List<String> BLOCKED = List.of("fuck", "shit", "bitch", "cunt", "nigg", "fag", "slut", "whore",
            "rape", "porn", "dick", "pussy", "admin", "moderator");

    private Nicknames() {}

    public static Optional<String> problem(String nickname) {
        if (nickname == null || !SHAPE.matcher(nickname).matches()) {
            return Optional.of("Use 3 to 16 letters, numbers or underscores.");
        }
        String key = key(nickname).replace("_", "").replace("0", "o").replace("1", "i").replace("3", "e").replace("4", "a").replace("5", "s");
        for (String word : BLOCKED) if (key.contains(word)) return Optional.of("Please choose a different nickname.");
        return Optional.empty();
    }

    /** Nicknames are unique regardless of case. */
    public static String key(String nickname) {
        return nickname.toLowerCase(Locale.ROOT);
    }
}
