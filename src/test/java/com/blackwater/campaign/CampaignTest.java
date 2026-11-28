package com.blackwater.campaign;

import static org.assertj.core.api.Assertions.*;

import com.blackwater.agent.*;
import com.blackwater.engine.*;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;

class CampaignTest {
    @Test
    void thirtyLevelsInFiveSectorsAllSolvableByLogic() {
        assertThat(Levels.all()).hasSize(30);
        assertThat(Levels.all().stream().map(Level::id).distinct()).hasSize(30);
        for (Sector sector : Sector.values()) assertThat(Levels.of(sector)).extracting(Level::number).containsExactly(1, 2, 3, 4, 5, 6);
        GameEngine engine = new GameEngine();
        for (Level level : Levels.all()) {
            GameState state = engine.newGame(level.sector().config(), level.seed());
            PlayerView v = engine.view(state);
            assertThat(new LogicAgent().decide(v).winChance()).as("level %s needs no luck", level.id()).isCloseTo(1, within(1e-9));
            while (v.status() == Status.ACTIVE) v = engine.apply(state, new LogicAgent().decide(v).action());
            assertThat(v.status()).as(level.id()).isEqualTo(Status.ESCAPED);
            assertThat(v.power()).as("AI power on %s", level.id()).isEqualTo(level.aiPower());
            assertThat(level.targetSeconds()).isEqualTo(15 + 4 * level.aiActions());
        }
    }

    @Test
    void starsRewardEscapeTimeAndPowerButHelpCapsAtOne() {
        Level level = Levels.find("2-3").orElseThrow();
        Duration fast = level.target();
        Duration slow = level.target().plusSeconds(1);
        assertThat(level.stars(false, fast, 99, false)).isZero();
        assertThat(level.stars(true, slow, level.aiPower() - 1, false)).isEqualTo(1);
        assertThat(level.stars(true, fast, level.aiPower() - 1, false)).isEqualTo(2);
        assertThat(level.stars(true, slow, level.aiPower(), false)).isEqualTo(2);
        assertThat(level.stars(true, fast, level.aiPower(), false)).isEqualTo(3);
        assertThat(level.stars(true, fast, level.aiPower(), true)).isEqualTo(1);
    }

    @Test
    void progressUnlocksInOrderAndKeepsTheBestOfEach() {
        Progress p = new Progress();
        List<Level> all = Levels.all();
        assertThat(p.unlocked(all.get(0))).isTrue();
        assertThat(p.unlocked(all.get(1))).isFalse();
        assertThat(p.current()).isEqualTo(all.get(0));
        assertThat(p.record("1-1", new Progress.Best(1, 50_000, 2))).isTrue();
        assertThat(p.record("1-1", new Progress.Best(1, 60_000, 1))).isFalse();
        assertThat(p.record("1-1", new Progress.Best(2, 70_000, 5))).isTrue();
        assertThat(p.best(all.get(0)).orElseThrow()).isEqualTo(new Progress.Best(2, 50_000, 5));
        assertThat(p.unlocked(all.get(1))).isTrue();
        assertThat(p.current()).isEqualTo(all.get(1));
        for (Level l : all.subList(0, 6)) p.record(l.id(), new Progress.Best(3, 1, 1));
        assertThat(p.unlocked(Levels.of(Sector.PUMPS).get(0))).isTrue();
        assertThat(p.stars(Sector.SHALLOWS)).isEqualTo(18);
        assertThat(p.stars()).isEqualTo(18);
    }
}
