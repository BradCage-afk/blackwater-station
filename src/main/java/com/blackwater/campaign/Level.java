package com.blackwater.campaign;

import java.time.Duration;

/**
 * One campaign station. The AI cleared it without needing luck; {@code aiPower} is what it had left,
 * which is the bar for the third star.
 */
public record Level(Sector sector, int number, long seed, int aiPower, int aiActions, int targetSeconds) {
    public String id() {
        return sector.number() + "-" + number;
    }

    public Duration target() {
        return Duration.ofSeconds(targetSeconds);
    }

    /** One star for escaping, one for beating the time, one for matching the AI's power. Help caps it at one. */
    public int stars(boolean escaped, Duration time, int powerLeft, boolean assisted) {
        if (!escaped) return 0;
        if (assisted) return 1;
        return 1 + (time.compareTo(target()) <= 0 ? 1 : 0) + (powerLeft >= aiPower ? 1 : 0);
    }
}
