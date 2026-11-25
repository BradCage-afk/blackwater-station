package com.blackwater.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import org.junit.jupiter.api.Test;

class StationGeneratorTest {
    private final GameConfig config = GameConfig.expert();
    private final StationGenerator generator = new StationGenerator();

    @Test
    void thousandSeedsAllProduceValidFairStations() {
        long tours = 0;
        for (long seed = 0; seed < 1_000; seed++) {
            Station s = generator.generate(config, seed);
            StationMap map = s.map();
            assertThat(map.size()).isEqualTo(16);
            assertThat(map.neighbours(StationMap.AIRLOCK)).hasSize(3);
            assertThat(map.distances(StationMap.AIRLOCK, r -> true)).doesNotContain(-1);
            for (Room room : map.rooms()) {
                assertThat(map.rooms().get(room.id())).isEqualTo(room);
                assertThat(room.neighbours()).hasSizeBetween(1, 4).doesNotContain(room.id());
                for (int n : room.neighbours()) assertThat(map.neighbours(n)).contains(room.id());
                assertThat(room.x()).isBetween(0, 1000);
                assertThat(room.y()).isBetween(0, 1000);
            }
            assertThat(s.cores()).hasSize(3);
            assertThat(s.hazards()).hasSize(6);
            for (Hazard type : Ruleset.EXPERT.hazards()) {
                assertThat(Collections.frequency(s.hazards().values(), type)).isEqualTo(2);
            }
            Set<Integer> safe = StationRules.knownSafe(map, s.cores());
            assertThat(safe).hasSize(7);
            assertThat(Collections.disjoint(safe, s.hazards().keySet())).isTrue();
            assertThat(StationRules.needsDeduction(map, s.cores())).isTrue();
            int tour = StationRules.tourLength(map, s.cores(), s.hazards().keySet());
            assertThat(tour).isBetween(1, 16);
            tours += tour;
        }
        System.out.printf("1,000 stations: average hazard-free tour %.2f moves%n", tours / 1000.0);
    }

    @Test
    void sameSeedGivesSameStationAndSeedsDiffer() {
        Set<Station> distinct = new HashSet<>();
        for (long seed = 0; seed < 100; seed++) {
            Station first = generator.generate(config, seed);
            assertThat(generator.generate(config, seed)).isEqualTo(first);
            distinct.add(first);
        }
        assertThat(distinct).hasSize(100);
    }

    @Test
    void thousandNormalStationsAreFairWithFiveFloodedRooms() {
        GameConfig normal = GameConfig.normal();
        for (long seed = 0; seed < 1_000; seed++) {
            Station s = generator.generate(normal, seed);
            assertThat(s.hazards()).hasSize(5);
            assertThat(s.hazards().values()).containsOnly(Hazard.FLOODED);
            assertThat(Collections.disjoint(StationRules.knownSafe(s.map(), s.cores()), s.hazards().keySet())).isTrue();
            assertThat(StationRules.needsDeduction(s.map(), s.cores())).isTrue();
            assertThat(StationRules.tourLength(s.map(), s.cores(), s.hazards().keySet())).isBetween(1, 14);
        }
    }
}
