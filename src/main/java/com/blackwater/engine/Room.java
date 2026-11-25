package com.blackwater.engine;

import java.util.SortedSet;

/** A room on the public blueprint. Coordinates are on a 0-1000 square, for drawing. */
public record Room(int id, int x, int y, SortedSet<Integer> neighbours) {}
