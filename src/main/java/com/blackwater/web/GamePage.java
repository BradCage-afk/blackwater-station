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
        return Html.page("<main class=\"game" + (level() == null ? "" : " sector-" + level().sector().number()) + "\">\n<h1 class=\"visually-hidden\">Blackwater Station</h1>\n" + map.render()
                + "<div class=\"side\">\n" + status() + TABS
                + "<div class=\"panel play\">\n" + (live ? lesson() + briefing() + ai() + actions(map) : ending() + ai()) + "</div>\n"
                + "<div class=\"panel journal\">\n" + journal() + "</div>\n"
                + "<div class=\"panel help guide\">\n" + Html.guide(v.config().rules()) + "</div>\n"
                + "</div>\n</main>\n", page.autoplay() == null ? ""
                : "<meta http-equiv=\"refresh\" content=\"%d;url=/play/%s\">\n".formatted(page.autoplay().seconds(), page.id()));
    }

    private com.blackwater.campaign.Level level() {
        return page.run() == null ? null : page.run().level();
    }

    private String status() {
        String cores = v.cores().stream().map(c -> "<svg viewBox=\"0 0 24 24\"><path class=\"core" + (v.collected().contains(c) ? "" : " taken")
                + "\" d=\"M12 3 L21 12 L12 21 L3 12 Z\"/></svg>").sorted().collect(Collectors.joining());
        String leave = page.tutorial() && live ? "Leave tutorial" : "Leave";
        return """
                <header class="status">
                %s                <div class="power%s"><span class="name">Power</span><strong>%d</strong></div>
                <div><span class="name">Cores</span><span class="cores" role="img" aria-label="%d of %d">%s</span></div>
                <div class="time"><span class="name">Time</span><strong data-elapsed="%d" data-over="%s">%s</strong></div>
                <a class="button leave" href="%s">%s</a>
                <div class="charge" aria-hidden="true">%s</div>
                </header>
                """.formatted(level() == null ? "" : "<p class=\"chip\">Level " + level().id() + " · " + level().sector().title() + "</p>\n",
                v.power() <= 4 ? " low" : "", v.power(), v.collected().size(), v.cores().size(), cores,
                page.run().elapsedMillis(), page.run().over(), Html.clock(page.run().elapsedMillis()),
                level() == null ? "/?run=" + page.id() : "/campaign", leave, "<i class=\"lit\"></i>".repeat(v.power()) + "<i></i>".repeat(v.config().power() - v.power()));
    }

    private String lesson() {
        Tutorial.Step step = page.step();
        if (step == null) return "";
        return "<section class=\"lesson\" role=\"status\"><p class=\"odds\">Tutorial, step %d of %d</p><progress aria-hidden=\"true\" value=\"%d\" max=\"%d\"></progress><p>%s</p><p class=\"todo\">%s</p></section>\n"
                .formatted(page.stepNumber(), page.stepCount(), page.stepNumber() - 1, page.stepCount(), step.happened(), todo(step));
    }

    private String todo(Tutorial.Step step) {
        if (mode != Mode.MOVE) return name(mode) + " is on. Now click " + v.map().name(step.room()) + " on the map.";
        return (tooEarly ? "Not yet, that comes later. " : "") + step.todo();
    }

    private static String name(Mode mode) {
        return Wording.capital(mode.path());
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
        return (page.tutorial() || page.autoplay() != null ? "" : latest() + (mode == Mode.MOVE && v.actions() > 1 ? "" : "<p class=\"hint" + (mode == Mode.MOVE ? "" : " on") + "\" role=\"status\">" + hint(map) + "</p>\n"))
                + (page.autoplay() != null ? assistant() : "<div class=\"buttons\">\n" + modeLink(Mode.MOVE, "Move", "Go to a connected room", c.moveCost(), "")
                + (normal ? modeLink(Mode.SCAN, "Scan", "Is a connected room flooded?", c.scanCost(), "s")
                : post("ping", guide("ping"), "accesskey=\"p\"" + (canPing ? "" : " disabled"), label("Ping", "Count hazards nearby", c.pingCost()))
                + modeLink(Mode.BRACE, "Brace", "Make a room safe to enter", c.braceCost(), "b")
                + modeLink(Mode.MARK, "Mark", "Note a room you suspect", 0, "m")) + "</div>\n"
                + (page.tutorial() ? "" : assistant()))
                + (page.message() == null ? "" : "<p class=\"error\" role=\"alert\">" + Html.escape(page.message()) + "</p>\n");
    }

    private String assistant() {
        boolean playing = page.autoplay() != null;
        String speeds = Arrays.stream(Autoplay.values()).map(a -> "<button name=\"speed\" value=\"%s\" aria-pressed=\"%s\">%s</button>"
                .formatted(a.path(), a == page.autoplay(), Wording.capital(a.path()))).collect(Collectors.joining());
        return "<section class=\"assistant\" aria-label=\"AI tools\">\n<div class=\"tools\">\n"
                + (playing ? "" : post("agent", "", "accesskey=\"a\"" + (page.aiReason() == null ? "" : " autofocus"), "AI step"))
                + "<form method=\"post\" action=\"/play/%s/autoplay\">%s<button class=\"%s\" name=\"speed\" value=\"%s\">%s</button></form>\n"
                .formatted(page.id(), turn(), playing ? "primary" : "", playing ? "off" : "normal", playing ? "Pause" : "Autoplay")
                + post("risks", "", "aria-pressed=\"" + (page.risks() != null) + "\"", "Risk map") + "</div>\n"
                + (playing ? "<form class=\"speeds\" method=\"post\" action=\"/play/" + page.id() + "/autoplay\" aria-label=\"Speed\">" + turn() + speeds + "</form>\n" : "")
                + (page.risks() == null ? "" : "<p class=\"scale\"><span>Safe</span><i class=\"heat-0\"></i><i class=\"heat-1\"></i><i class=\"heat-2\"></i><i class=\"heat-3\"></i><i class=\"heat-4\"></i><span>Deadly</span></p>\n")
                + "</section>\n";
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
        return "<form method=\"post\" action=\"/play/%s/%s%s\">%s<button class=\"%s\" %s>%s</button></form>\n".formatted(page.id(), path,
                path.equals("agent") ? "" : "#board", turn(), css, attributes, label);
    }

    /** Hidden field that lets the server ignore clicks made on an out-of-date page. */
    String turn() {
        return turn(page);
    }

    static String turn(PageState page) {
        return "<input type=\"hidden\" name=\"turn\" value=\"" + page.version() + "\">";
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
        if (level() != null) return levelEnd();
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
                <section class="ending %s" role="status">
                <h2>%s</h2>
                <p>%s</p>
                <p class="rival">%s</p>
                %s
                <p class="odds">Seed %d</p>
                <form method="post" action="/play"><input type="hidden" name="mode" value="%s"><button class="primary">New station</button>
                <button name="seed" value="%d">Retry this station</button></form>
                </section>
                """.formatted(v.status() == Status.ESCAPED ? "win" : "loss", Wording.endTitle(v),
                Wording.endCause(v, page.lossRisk()).stream().map(Html::escape).collect(Collectors.joining("</p>\n<p>")), page.rival(), hazards, page.seed(), rules, page.seed());
    }

    /** The level-clear screen: stars, time against the target, power against the AI, and what to do next. */
    private String levelEnd() {
        var level = level();
        var run = page.run();
        boolean won = v.status() == Status.ESCAPED;
        String stars = java.util.stream.IntStream.range(0, 3).mapToObj(i -> "<span class=\"big-star" + (i < run.stars() ? " on" : "")
                + "\" style=\"--i:" + i + "\">" + Html.STAR + "</span>").collect(Collectors.joining());
        String next = com.blackwater.campaign.Levels.next(level).map(n -> "<form method=\"post\" action=\"/campaign/" + n.id()
                + "\"><button class=\"primary\">Next: level " + n.id() + "</button></form>").orElse("<p class=\"rival\">That was the last station. Well flown.</p>");
        String retry = "<form method=\"post\" action=\"/campaign/" + level.id() + "\"><button" + (won ? "" : " class=\"primary\"") + ">Retry " + level.id() + "</button></form>";
        String body = won ? """
                <div class="stars" role="img" aria-label="%d of 3 stars">%s</div>
                <dl class="score">
                <div class="%s"><dt>Time</dt><dd>%s <small>target %s</small></dd></div>
                <div class="%s"><dt>Power left</dt><dd>%d <small>AI had %d</small></dd></div>
                </dl>
                %s""".formatted(run.stars(), stars, run.stars() > 0 && !run.assisted() && run.elapsedMillis() <= level.targetSeconds() * 1000L ? "met" : "missed",
                Html.clock(run.elapsedMillis()), Html.clock(level.targetSeconds() * 1000L),
                !run.assisted() && v.power() >= level.aiPower() ? "met" : "missed", v.power(), level.aiPower(),
                run.assisted() ? "<p class=\"odds\">The AI helped on this run, so it earns one star.</p>" : "")
                : Wording.endCause(v, page.lossRisk()).stream().map(t -> "<p>" + Html.escape(t) + "</p>").collect(Collectors.joining("\n"));
        return """
                <section class="ending level-end %s" role="status">
                <p class="kicker">Level %s · %s</p>
                <h2>%s</h2>
                %s
                <div class="end-buttons">%s%s<a class="button" href="/campaign">Campaign map</a></div>
                </section>
                """.formatted(won ? "win" : "loss", level.id(), level.sector().title(), won ? "Station cleared" : Wording.endTitle(v),
                body, won ? next : "", retry);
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
