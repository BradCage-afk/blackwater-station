package com.blackwater.agent;

/** One possible arrangement of hazards. Each field is a bit set of room ids; flooded is used in normal games only. */
record Layout(int breaches, int cables, int unstable, int flooded) {
    int all() {
        return breaches | cables | unstable | flooded;
    }

    /** Everything a drone would read if these were its neighbours, packed into one number. */
    int reading(int rooms) {
        return ((breaches & rooms) != 0 ? 1 : 0) | ((cables & rooms) != 0 ? 2 : 0) | ((unstable & rooms) != 0 ? 4 : 0)
                | Integer.bitCount(flooded & rooms) << 3;
    }
}
