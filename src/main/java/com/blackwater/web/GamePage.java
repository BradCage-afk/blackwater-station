package com.blackwater.web;

import com.blackwater.engine.*;
import java.util.*;
import java.util.stream.Collectors;

final class GamePage {
    private final PageState page;
    private final PlayerView v;
    private final Mode mode;
    private final boolean live;
    private final boolean reveal;
    /** A tutorial player chose an action before its step, so Move stays on and the page says why. */
    private final boolean tooEarly;

    private GamePage(PageState page, Mode mode, boolean reveal) {
        this.page = page;
        this.v = page.view();
        this.live = v.status() == Status.ACTIVE;
        this.reveal = reveal && !live;
        boolean usable = live && mode.belongsTo(v.config().rules());
        this.tooEarly = usable && mode != Mode.MOVE && page.step() != null && !page.step().action().equals(mode.path());
        this.mode = usable && !tooEarly ? mode : Mode.MOVE;
    }

    static String render(PageState page, Mode mode, boolean reveal) {
        return new GamePage(page, mode, reveal).render();
    }

    private String render() {
        MapRenderer map = new MapRenderer(page, mode, reveal);
        return Html.page("<main class=\"game\">\n<h1 class=\"visually-hidden\">Blackwater Station</h1>\n" + map.render()
                + "<div class=\"side\">\n" + status() + TABS
                + "<div class=\"panel play\">\n" + (live ? lesson() + briefing() + ai() + actions(map) : ending() + ai()) + "</div>\n"
                + "<div class=\"panel journal\">\n" + journal() + "</div>\n"
                + "<div class=\"panel help guide\">\n" + Html.guide(v.config().rules()) + "<p><a class=\"quiet\" href=\"/\">Leave this run</a></p></div>\n"
                + "</div>\n</main>\n");
    }

    private String status() {
        return """
                <dl class="status">
                <div class="power"><dt>Power</dt><dd>%d</dd></div>
                <div><dt>Cores</dt><dd>%d of %d</dd></div>
                <div><dt>Actions</dt><dd>%d</dd></div>
                </dl>
                """.formatted(v.power(), v.collected().size(), v.cores().size(), v.actions());
    }

    private String lesson() {
        Tutorial.Step step = page.step();
        if (step == null) return "";
        return "<section class=\"lesson\" role=\"status\"><p class=\"odds\">Tutorial, step %d of %d</p><p>%s</p><p class=\"todo\">%s</p></section>\n"
                .formatted(page.stepNumber(), page.stepCount(), step.happened(), todo(step));
    }

    private String todo(Tutorial.Step step) {
        if (mode != Mode.MOVE) return name(mode) + " is on. Now click " + Wording.room(step.room()).toLowerCase(Locale.ROOT) + " on the map.";
        return (tooEarly ? "Not yet, that comes later. " : "") + step.todo();
    }

    private static String name(Mode mode) {
        return mode.path().substring(0, 1).toUpperCase(Locale.ROOT) + mode.path().substring(1);
    }

    /** Highlights the button the tutorial wants next, until its mode is on. */
    private String guide(String action) {
        return page.step() != null && page.step().action().equals(action) && !mode.path().equals(action) ? " next" : "";
    }

    private String briefing() {
        if (page.tutorial()) return "";
        String senses = Wording.senses(v).stream().map(s -> "<p>" + s + "</p>").collect(Collectors.joining());
        return "<p class=\"goal\">" + Wording.goal(v) + "</p>\n<div class=\"senses\" role=\"status\">" + senses + "</div>\n";
    }

    private String ai() {
        if (page.aiReason() == null) return "";
        String odds = page.aiLayouts() == null ? "" : "<p class=\"odds\">%,d possible layout%s left.</p>".formatted(
                page.aiLayouts(), page.aiLayouts() == 1 ? "" : "s");
        return "<div class=\"ai\" role=\"status\"><p>AI: " + Html.escape(page.aiReason()) + "</p>" + odds + "</div>\n";
    }

    private String actions(MapRenderer map) {
        GameConfig c = v.config();
        boolean canPing = !v.pings().containsKey(v.position()) && v.power() >= c.pingCost();
        boolean normal = c.rules() == Ruleset.NORMAL;
        return (page.tutorial() ? "" : latest() + "<p class=\"hint" + (mode == Mode.MOVE ? "" : " on") + "\" role=\"status\">" + hint(map) + "</p>\n")
                + "<div class=\"buttons\">\n" + modeLink(Mode.MOVE, "Move", "Go to a connected room", c.moveCost(), "")
                + (normal ? modeLink(Mode.SCAN, "Scan", "Is a connected room flooded?", c.scanCost(), "s")
                : post("ping", guide("ping"), "accesskey=\"p\"" + (canPing ? "" : " disabled"), label("Ping", "Count hazards within " + c.pingRange() + " corridors", c.pingCost()))
                + modeLink(Mode.BRACE, "Brace", "Make an unknown room safe to enter", c.braceCost(), "b")
                + modeLink(Mode.MARK, "Mark", "Note a room you suspect", 0, "m")) + "</div>\n"
                + (page.tutorial() ? "" : post("agent", "ai-step", "accesskey=\"a\"" + (page.aiReason() == null ? "" : " autofocus"),
                        "<span>AI step <small>Let the AI choose and explain one action</small></span>"))
                + (page.message() == null ? "" : "<p class=\"error\" role=\"alert\">" + Html.escape(page.message()) + "</p>\n");
    }

    /** What the last scan, ping or brace did. Moves are already explained by the clue. */
    private String latest() {
        PageState.Entry last = page.journal().get(0);
        boolean moved = last.power() == v.config().moveCost();
        return last.power() == 0 || moved || page.aiReason() != null ? "" : "<p class=\"latest\" role=\"status\">" + last.text() + "</p>\n";
    }

    private String modeLink(Mode target, String name, String help, int cost, String key) {
        return "<a class=\"button" + guide(target.path()) + "\" href=\"/play/%s?mode=%s#board\"%s%s>%s</a>\n".formatted(page.id(), target.path(),
                mode == target ? " aria-current=\"true\"" : "", key.isEmpty() ? "" : " accesskey=\"" + key + "\"", label(mode == target && target != Mode.MOVE ? name + " is on" : name, help, cost));
    }

    private static String label(String name, String help, int cost) {
        return "<span>" + name + " <small>" + help + "</small></span><span class=\"cost\">" + cost + "</span>";
    }

    private String post(String path, String css, String attributes, String label) {
        return "<form method=\"post\" action=\"/play/%s/%s\"><button class=\"%s\" %s>%s</button></form>\n".formatted(page.id(), path, css, attributes, label);
    }

    private String hint(MapRenderer map) {
        GameConfig c = v.config();
        return switch (mode) {
            case SCAN -> v.power() < c.scanCost() ? "Scanning needs " + c.scanCost() + " power. Press Move to go on."
                    : map.anyAllowed() ? "Scan is on. Click a highlighted room to check it." : "No connected room needs scanning. Press Move to go on.";
            case MARK -> "Mark is on. Click any unknown room to add or remove a ?. It is only a note to yourself. Press Move to go on.";
            case BRACE -> v.power() < c.braceCost() ? "Bracing needs " + c.braceCost() + " power. Press Move to go on."
                    : map.anyAllowed() ? "Brace is on. Click a highlighted room. You can then enter it safely."
                    : "No connected room needs bracing. Press Move to go on.";
            case MOVE -> "Click a thick-outlined room to move."
                    + (c.rules() == Ruleset.NORMAL ? "" : v.pings().containsKey(v.position()) ? " You have already pinged here."
                    : v.power() < c.pingCost() ? " Pinging needs " + c.pingCost() + " power." : "");
        };
    }

    private String ending() {
        String rules = v.config().rules().name().toLowerCase(Locale.ROOT);
        if (page.tutorial()) {
            return """
                    <section class="ending" role="status">
                    <h2>Tutorial complete</h2>
                    <p>%s</p>
                    <form method="post" action="/play"><input type="hidden" name="mode" value="%s"><button class="primary">Play a real station</button></form>
                    </section>
                    """.formatted(page.lesson(), rules);
        }
        String hazards = reveal ? "<p class=\"odds\">Every hazard is now on the map.</p>"
                : "<p><a href=\"/play/" + page.id() + "?reveal=true\">Show the hazards</a> <span class=\"odds\">(spoils a retry)</span></p>";
        return """
                <section class="ending" role="status">
                <h2>%s</h2>
                <p>%s</p>
                <p class="rival">%s</p>
                %s
                <p class="odds">Seed %d</p>
                <form method="post" action="/play"><input type="hidden" name="mode" value="%s"><button class="primary">New station</button>
                <button name="seed" value="%d">Retry this station</button></form>
                </section>
                """.formatted(Wording.endTitle(v), Wording.endCause(v), page.rival(), hazards, page.seed(), rules, page.seed());
    }

    private String journal() {
        String entries = page.journal().stream().map(e -> "<li><span>" + e.text() + "</span>"
                + (e.power() == 0 ? "" : "<span class=\"cost\" aria-label=\"" + e.power() + " power spent\">&minus;" + e.power() + "</span>") + "</li>\n")
                .collect(Collectors.joining());
        return "<ol role=\"log\" aria-label=\"Journal, newest first\">\n" + entries + "</ol>\n";
    }

    /** Tabs are radio buttons styled with CSS, so they need no script. Play is shown after every action. */
    private static final String TABS = """
            <fieldset class="tabs"><legend class="visually-hidden">Panel</legend>
            <label><input type="radio" name="tab" id="tab-play" checked>Play</label>
            <label><input type="radio" name="tab" id="tab-journal">Journal</label>
            <label><input type="radio" name="tab" id="tab-help">Help</label>
            </fieldset>
            """;
}
