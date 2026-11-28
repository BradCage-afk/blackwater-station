package com.blackwater.web;

import com.blackwater.engine.*;

final class HomePage {
    private static final String PICTURE = picture();

    private HomePage() {}

    /** {@code run} is the id of a run that can be resumed, or null. */
    static String render(String message, String seed, String run) {
        return render(message, seed, run, false, null);
    }

    /** {@code intro} plays the dark opening, for visitors arriving from elsewhere. */
    static String render(String message, String seed, String run, boolean intro, com.blackwater.account.Player me) {
        String resume = run == null ? "" : "<a class=\"button primary\" href=\"/play/" + run + "\">Resume your run</a>\n";
        return Html.page("""
                <main class="home%s">%s%s
                <div class="pitch">
                <h1>Blackwater Station</h1>
                %s
                <p class="lead">Each room shows how many flooded rooms are next door. Grab 3 cores and get out before the power dies.</p>
                <div class="starts">
                %s<a class="button %s" href="/campaign">Campaign</a>
                <form method="post" action="/play"><button>%s</button></form>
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
                """.formatted(intro ? " with-intro" : "", intro ? Signature.INTRO : "", AccountPages.corner(me), Signature.credit("headline"), resume, run == null ? "primary" : "", "Free play", Html.escape(message), Html.escape(seed), PICTURE));
    }

    /** A fixed station at the start of a run, drawn by the same code as the game. */
    private static String picture() {
        GameEngine engine = new GameEngine();
        PlayerView view = engine.view(engine.newGame(GameConfig.normal(), 21));
        return new MapRenderer(PageState.picture(view), Mode.MOVE, false).picture();
    }
}
