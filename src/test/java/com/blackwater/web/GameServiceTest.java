package com.blackwater.web;

import static org.assertj.core.api.Assertions.*;

import java.time.*;
import org.junit.jupiter.api.Test;

class GameServiceTest {
    private static final class MovableClock extends Clock {
        Instant now = Instant.EPOCH;
        @Override public Instant instant() { return now; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        void advance(int minutes) { now = now.plus(Duration.ofMinutes(minutes)); }
    }

    private final MovableClock clock = new MovableClock();
    private final GameService games = new GameService(clock, Duration.ofHours(2), 2);

    @Test
    void idleGamesExpireAndUsingOneKeepsItAlive() {
        String used = games.create(1L).id();
        String idle = games.create(2L).id();
        clock.advance(90);
        games.get(used);
        clock.advance(60);
        assertThatThrownBy(() -> games.get(idle)).isInstanceOf(GameNotFoundException.class);
        assertThat(games.get(used).id()).isEqualTo(used);
        games.removeIdle();
        assertThat(games.size()).isEqualTo(1);
    }

    @Test
    void fullServerRefusesNewGamesUntilOldOnesExpire() {
        games.create(1L);
        String second = games.create(2L).id();
        assertThatThrownBy(() -> games.create(3L)).isInstanceOf(TooManyGamesException.class);
        clock.advance(11);
        games.get(second);
        assertThatCode(() -> games.create(3L)).doesNotThrowAnyException();
        assertThat(games.get(second).id()).isEqualTo(second);
        assertThatThrownBy(() -> games.create(4L)).isInstanceOf(TooManyGamesException.class);
    }

    @Test
    void autoplayStepsOncePerInterval() {
        String id = games.create(4L).id();
        games.autoplay(id, Autoplay.NORMAL);
        assertThat(games.page(id).view().actions()).isEqualTo(1);
        assertThat(games.page(id).view().actions()).isEqualTo(1);
        clock.now = clock.now.plusSeconds(2);
        assertThat(games.page(id).view().actions()).isEqualTo(2);
        PageState page = games.page(id);
        for (int i = 0; i < 40 && page.autoplay() != null; i++) {
            clock.now = clock.now.plusSeconds(2);
            page = games.page(id);
        }
        assertThat(page.view().status()).isNotEqualTo(com.blackwater.engine.Status.ACTIVE);
        assertThat(page.autoplay()).isNull();
    }
}
