package com.blackwater.web;

import java.time.Duration;
import java.util.*;

/** How often the AI acts while its page is open. The page refreshes itself at this pace. */
enum Autoplay {
    SLOW(4), NORMAL(2), FAST(1);

    private final int seconds;

    Autoplay(int seconds) {
        this.seconds = seconds;
    }

    /** Empty for "off" or anything unknown. */
    static Optional<Autoplay> of(String name) {
        return Arrays.stream(values()).filter(a -> a.path().equals(name)).findFirst();
    }

    String path() {
        return name().toLowerCase(Locale.ROOT);
    }

    int seconds() {
        return seconds;
    }

    /** Slightly short of the refresh time, so a refresh that arrives a little early still counts. */
    Duration pause() {
        return Duration.ofMillis(seconds * 1000L - 300);
    }
}
