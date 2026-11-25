package com.blackwater.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.blackwater.web.GameResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Stations that look alike to the player must produce byte-identical responses. */
class HiddenInformationTest {
    @Test
    void responseIsIdenticalForLayoutsThatLookTheSame() throws Exception {
        GameConfig config = GameConfig.expert();
        GameEngine engine = new GameEngine();
        ObjectMapper json = new ObjectMapper();
        int compared = 0;
        for (long seed = 0; seed < 50; seed++) {
            Station real = new StationGenerator().generate(config, seed);
            List<Integer> rooms = new ArrayList<>(real.hazards().keySet());
            for (int i = 0; i < rooms.size(); i++) for (int j = i + 1; j < rooms.size(); j++) {
                SortedMap<Integer, Hazard> swapped = new TreeMap<>(real.hazards());
                swapped.put(rooms.get(i), real.hazards().get(rooms.get(j)));
                swapped.put(rooms.get(j), real.hazards().get(rooms.get(i)));
                Station other = new Station(real.map(), real.cores(), swapped);
                if (swapped.equals(real.hazards()) || !real.perceptsAt(0).equals(other.perceptsAt(0))) continue;
                String a = json.writeValueAsString(GameResponse.of("x", engine.view(new GameState(config, real)), 1));
                String b = json.writeValueAsString(GameResponse.of("x", engine.view(new GameState(config, other)), 2));
                assertThat(a).isEqualTo(b);
                compared++;
            }
        }
        assertThat(compared).isGreaterThan(100);
    }
}
