package com.blackwater.web;

import com.blackwater.engine.*;

final class HomePage {
    private static final String PICTURE = picture();

    /**
     * The maker's signature. A drone flies in, its lamp writes the line as it passes, then it parks and hovers.
     * The text is always in the page, so screen readers and reduced motion get it at once.
     */
    private static final String CREDIT = """
            <p class="credit"><span class="credit-text"><span class="made">Made by</span> <strong>Anshuman</strong></span><span class="credit-drone" aria-hidden="true"><span class="ping"></span><svg viewBox="-40 -22 80 72">
            <defs><linearGradient id="credit-beam" x1="0" y1="0" x2="0" y2="1"><stop class="beam-top" offset="0"/><stop class="beam-end" offset="1"/></linearGradient></defs>
            <path class="beam" d="M-5 7 L-22 50 L22 50 L5 7 Z" fill="url(#credit-beam)"/>
            <g class="hover">
            <path class="arm" d="M-28 -3 H28 M-24 -3 V-9 M24 -3 V-9"/>
            <ellipse class="rotor" cx="-24" cy="-10" rx="12" ry="2"/>
            <ellipse class="rotor" cx="24" cy="-10" rx="12" ry="2"/>
            <rect class="body" x="-12" y="-6" width="24" height="12" rx="6"/>
            <circle class="lens" cy="6" r="3.2"/>
            <circle class="nav port" cx="-28" cy="-3" r="2"/>
            <circle class="nav starboard" cx="28" cy="-3" r="2"/>
            </g></svg></span></p>""";

    private HomePage() {}

    /** {@code run} is the id of a run that can be resumed, or null. */
    static String render(String message, String seed, String run) {
        String resume = run == null ? "" : "<a class=\"button primary\" href=\"/play/" + run + "\">Resume your run</a>\n";
        return Html.page("""
                <main class="home">
                <div class="pitch">
                <h1>Blackwater Station</h1>
                %s
                <p class="lead">Each room shows how many flooded rooms are next door. Grab 3 cores and get out before the power dies.</p>
                <div class="starts">
                %s<form method="post" action="/play"><button class="%s">%s</button></form>
                <form method="post" action="/tutorial"><button>Tutorial, 8 quick moves</button></form>
                </div>
                <p id="home-message" class="error" role="alert">%s</p>
                <details class="more"><summary>Expert mode and seeds</summary>
                <p>Expert has three hazard types and typed clues instead of numbers, with Ping, Brace and Mark.</p>
                <form method="post" action="/tutorial"><button name="mode" value="expert">Expert tutorial, 9 moves</button></form>
                <form method="post" action="/play">
                <label>Seed, optional <input name="seed" inputmode="numeric" autocomplete="off" aria-describedby="home-message" value="%s"></label>
                <button name="mode" value="normal">Play Normal</button>
                <button name="mode" value="expert">Play Expert</button>
                </form></details>
                </div>
                <div class="picture">%s</div>
                </main>
                """.formatted(CREDIT, resume, run == null ? "primary" : "", run == null ? "Play" : "New station", Html.escape(message), Html.escape(seed), PICTURE));
    }

    /** A fixed station at the start of a run, drawn by the same code as the game. */
    private static String picture() {
        GameEngine engine = new GameEngine();
        PlayerView view = engine.view(engine.newGame(GameConfig.normal(), 21));
        return new MapRenderer(PageState.picture(view), Mode.MOVE, false).picture();
    }
}
