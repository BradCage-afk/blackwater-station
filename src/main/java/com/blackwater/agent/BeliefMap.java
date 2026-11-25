package com.blackwater.agent;

import com.blackwater.engine.PlayerView;
import java.util.*;

/** Exact hazard probabilities: the share of layouts still possible in which a room holds a hazard. */
public record BeliefMap(int layouts, List<RoomBelief> rooms) {
    public enum Knowledge { SAFE, DANGEROUS, UNKNOWN }

    /** A braced room keeps its hazard risk here; {@code braced} says entering it is safe anyway. */
    public record RoomBelief(int room, Knowledge knowledge, double risk, double breach, double cable,
                             double unstable, boolean braced) {}

    public static BeliefMap of(PlayerView view) {
        return of(view, Layouts.consistentWith(view));
    }

    static BeliefMap of(PlayerView view, List<Layout> layouts) {
        List<RoomBelief> rooms = new ArrayList<>();
        double total = layouts.size();
        for (int room = 0; room < view.map().size(); room++) {
            int bit = 1 << room;
            long breach = layouts.stream().filter(l -> (l.breaches() & bit) != 0).count();
            long cable = layouts.stream().filter(l -> (l.cables() & bit) != 0).count();
            long unstable = layouts.stream().filter(l -> (l.unstable() & bit) != 0).count();
            long any = layouts.stream().filter(l -> (l.all() & bit) != 0).count();
            Knowledge knowledge = any == 0 ? Knowledge.SAFE
                    : any == layouts.size() ? Knowledge.DANGEROUS : Knowledge.UNKNOWN;
            rooms.add(new RoomBelief(room, knowledge, any / total, breach / total, cable / total,
                    unstable / total, view.braced().contains(room)));
        }
        return new BeliefMap(layouts.size(), List.copyOf(rooms));
    }
}
