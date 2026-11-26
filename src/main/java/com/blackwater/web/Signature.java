package com.blackwater.web;

/** The maker's signature, shown on the home page only, and the drone art it uses. Pure SVG and CSS; the text is always in the page. */
final class Signature {
    private Signature() {}

    /**
     * A top-down quadcopter facing right: four rotors, a body with a front lens, navigation lights, and the pool of
     * light its lamp casts. {@code id} keeps gradient ids unique when a page holds more than one drone.
     */
    static String drone(String id) {
        StringBuilder rotors = new StringBuilder();
        int[][] corners = {{30, -30}, {30, 30}, {-30, -30}, {-30, 30}};
        for (int i = 0; i < corners.length; i++) {
            rotors.append("<g transform=\"translate(%d %d)\"><circle class=\"disc\" r=\"17\"/><g class=\"blades%s\"><rect x=\"-16\" y=\"-1.7\" width=\"32\" height=\"3.4\" rx=\"1.7\"/><rect x=\"-1.7\" y=\"-16\" width=\"3.4\" height=\"32\" rx=\"1.7\"/></g><circle class=\"hub\" r=\"4\"/></g>"
                    .formatted(corners[i][0], corners[i][1], i % 2 == 0 ? "" : " reverse"));
        }
        return """
                <svg class="drone-art" viewBox="-62 -62 124 124"><defs><radialGradient id="pool-%1$s"><stop class="pool-in" offset="0"/><stop class="pool-out" offset="1"/></radialGradient></defs>
                <circle class="beam" r="60" fill="url(#pool-%1$s)"/>
                <g class="hover"><path class="arm" d="M-30 -30 L30 30 M-30 30 L30 -30"/>%2$s
                <path class="body" d="M-20 -9 Q-20 -14 -14 -14 H10 Q22 -14 24 0 Q22 14 10 14 H-14 Q-20 14 -20 9 Z"/>
                <rect class="canopy" x="-10" y="-7" width="20" height="14" rx="7"/>
                <circle class="lens" cx="20" r="3.2"/>
                <circle class="nav port" cx="41" cy="-41" r="2.6"/><circle class="nav starboard" cx="41" cy="41" r="2.6"/>
                <circle class="nav tail" cx="-41" cy="-41" r="2"/><circle class="nav tail" cx="-41" cy="41" r="2"/>
                </g></svg>""".formatted(id, rotors);
    }

    /** The drone flies in, its lamp writes the line as it passes, then it parks and hovers. */
    static String credit(String variant) {
        return "<p class=\"credit " + variant + "\"><span class=\"credit-text\"><span class=\"made\">Made by</span> <strong>Anshuman</strong></span>"
                + "<span class=\"credit-drone\" aria-hidden=\"true\"><span class=\"ping\"></span>" + drone("credit-" + variant) + "</span></p>";
    }

    /** First arrival only: the station is dark, the drone's lamp sweeps across it, then the lights come on. */
    static final String INTRO = "<div class=\"intro\" aria-hidden=\"true\"><div class=\"dark\"></div><div class=\"intro-drone\">"
            + drone("intro") + "</div></div>";
}
