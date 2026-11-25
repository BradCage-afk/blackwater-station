package com.blackwater.engine;

import java.util.*;
import java.util.function.IntPredicate;

/** The blueprint: rooms and corridors. Public to the player; contains no hazard information. */
public record StationMap(List<Room> rooms) {
    public static final int AIRLOCK = 0;

    public StationMap {
        rooms = List.copyOf(rooms);
    }

    public int size() {
        return rooms.size();
    }

    public boolean contains(int room) {
        return room >= 0 && room < size();
    }

    /** A room's name in a sentence. */
    public String name(int room) {
        return room == AIRLOCK ? "the airlock" : "room " + rooms.get(room).label();
    }

    public SortedSet<Integer> neighbours(int room) {
        return rooms.get(room).neighbours();
    }

    /** Corridor distances from a start room, walking only through passable rooms; -1 if unreachable. */
    public int[] distances(int from, IntPredicate passable) {
        int[] distance = new int[size()];
        Arrays.fill(distance, -1);
        distance[from] = 0;
        Deque<Integer> queue = new ArrayDeque<>(List.of(from));
        while (!queue.isEmpty()) {
            int room = queue.remove();
            for (int next : neighbours(room)) {
                if (distance[next] < 0 && passable.test(next)) {
                    distance[next] = distance[room] + 1;
                    queue.add(next);
                }
            }
        }
        return distance;
    }
}
