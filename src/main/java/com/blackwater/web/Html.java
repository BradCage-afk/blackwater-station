package com.blackwater.web;

import com.blackwater.engine.Ruleset;
import org.springframework.web.util.HtmlUtils;

/** Shared page frame and the parts used on more than one page. */
final class Html {
    private Html() {}

    /** Changes whenever the style sheets do, so browsers can keep them forever without going stale. */
    private static final String VERSION = styleVersion();

    private static String styleVersion() {
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        for (String name : new String[]{"css/tokens.css", "css/main.css", "js/clock.js"}) {
            try (var in = Html.class.getResourceAsStream("/static/" + name)) {
                crc.update(in.readAllBytes());
            } catch (java.io.IOException | NullPointerException e) {
                throw new IllegalStateException("missing static file " + name, e);
            }
        }
        return Long.toHexString(crc.getValue());
    }

    static final String STAR = "<svg class=\"star\" viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"M12 2.5l2.9 6.2 6.6.8-4.9 4.6 1.3 6.6L12 17.4l-5.9 3.3 1.3-6.6-4.9-4.6 6.6-.8z\"/></svg>";
    static final String LOCK = "<svg class=\"lock\" viewBox=\"0 0 24 24\" aria-hidden=\"true\"><rect x=\"5\" y=\"10\" width=\"14\" height=\"10\" rx=\"2\"/><path d=\"M8 10V7a4 4 0 0 1 8 0v3\"/></svg>";

    static String clock(long millis) {
        long s = millis / 1000;
        return s / 60 + ":" + String.format("%02d", s % 60);
    }

    static String escape(String text) {
        return HtmlUtils.htmlEscape(text);
    }

    static String page(String body) {
        return page(body, "");
    }

    static String page(String body, String extraHead) {
        return ("""
                <!doctype html>
                <html lang="en">
                <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>Blackwater Station</title>
                <link rel="icon" href="data:,">
                <link rel="preconnect" href="https://fonts.googleapis.com">
                <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
                <link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Atkinson+Hyperlegible:wght@400;700&family=Saira+Extra+Condensed:wght@600&display=swap">
                <link rel="stylesheet" href="/css/tokens.css?v=STYLE_VERSION">
                <link rel="stylesheet" href="/css/main.css?v=STYLE_VERSION">
                <script src="/js/clock.js?v=STYLE_VERSION" defer></script>
                """ + extraHead + """
                </head>
                <body>
                """).replace("STYLE_VERSION", VERSION) + SYMBOLS + body + "</body>\n</html>\n";
    }

    private static final String SYMBOLS = """
            <svg class="symbols" aria-hidden="true">
            <symbol id="sym-pressure" viewBox="0 0 24 24"><path d="M12 3 C8 9 5 12 5 16 a7 6 0 0 0 14 0 C19 12 16 9 12 3 Z"/></symbol>
            <symbol id="sym-static" viewBox="0 0 24 24"><path d="M14 2 L5 14 H11 L9 22 L19 9 H13 Z"/></symbol>
            <symbol id="sym-vibration" viewBox="0 0 24 24"><path d="M2 9 L6 5 L10 9 L14 5 L18 9 L22 5 M2 19 L6 15 L10 19 L14 15 L18 19 L22 15"/></symbol>
            <symbol id="sym-tick" viewBox="0 0 24 24"><path d="M4 13 L10 19 L20 6"/></symbol>
            </svg>
            """;

    static String guide(Ruleset rules) {
        return rules == Ruleset.NORMAL ? NORMAL : EXPERT;
    }

    private static final String NORMAL = """
            <p><strong>Each room shows how many flooded rooms are next door. Grab 3 cores (diamonds) and get back to the airlock before the power dies.</strong></p>
            <ul>
            <li>You have 17 power. 6 rooms are flooded, and entering one destroys the drone.</li>
            <li>The shortest route to all the cores is always blocked by a flooded room.</li>
            <li>Green ticks are safe. Dashed rooms are unknown. Red is flooded.</li>
            <li><strong>Move</strong> (1 power): go to a connected room.</li>
            <li><strong>Scan</strong> (2 power): find out whether a connected room is flooded.</li>
            </ul>
            """;

    private static final String EXPERT = """
            <p><strong>Goal:</strong> collect all 3 cores (diamonds) and return to the airlock. You have 18 power, and every action except Mark spends some.</p>
            <p><strong>Danger:</strong> 6 rooms hide a hazard that destroys the drone, and one always blocks the shortest route to all the cores. Solid green rooms with a tick are safe. Dashed rooms are unknown.</p>
            <h3>Clues appear when you enter a room</h3>
            <ul class="clues">
            <li><svg aria-hidden="true"><use href="#sym-pressure"/></svg><span><strong>Pressure:</strong> a connected room has a hull breach.</span></li>
            <li><svg aria-hidden="true"><use href="#sym-static"/></svg><span><strong>Static:</strong> a connected room has a live cable.</span></li>
            <li><svg aria-hidden="true"><use href="#sym-vibration"/></svg><span><strong>Vibration:</strong> a connected room is unstable.</span></li>
            <li><span><strong>Quiet:</strong> every connected room is safe.</span></li>
            </ul>
            <h3>Your four actions</h3>
            <dl class="moves">
            <dt>Move, 1 power</dt><dd>Click a connected room to go there. This is on by default.</dd>
            <dt>Ping, 2 power</dt><dd>Counts the hazards within 2 corridors of you. It tells you how many, not where. Once per room.</dd>
            <dt>Brace, 5 power</dt><dd>Press Brace, then click a connected dashed room. You can enter it safely even if it holds a hazard. Use it when you would otherwise have to guess.</dd>
            <dt>Mark, free</dt><dd>Press Mark, then click rooms to put a ? on them. It changes nothing in the game.</dd>
            </dl>
            <h3>Example</h3>
            <p>You enter room B3 and feel static. Its only unknown neighbour is room C2, so C2 must hold the live cable. Go around it, or brace it and pass through.</p>
            """;
}
