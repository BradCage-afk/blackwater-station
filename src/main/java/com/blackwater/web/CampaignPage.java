package com.blackwater.web;

import com.blackwater.campaign.*;
import java.util.stream.Collectors;

/** The campaign map: five coloured sectors, six levels each, with stars and locks. */
final class CampaignPage {
    private CampaignPage() {}

    static String render(Progress progress, String message, com.blackwater.account.Player me) {
        Level current = progress.current();
        StringBuilder sectors = new StringBuilder();
        for (Sector sector : Sector.values()) {
            boolean open = progress.unlocked(Levels.of(sector).get(0));
            sectors.append("<section class=\"sector-card sector-%d%s\" aria-label=\"Sector %d, %s\">\n".formatted(
                    sector.number(), open ? "" : " locked", sector.number(), sector.title()));
            sectors.append("<header><p class=\"kicker\">Sector %d · %s rules</p><h2>%s</h2><p class=\"sector-stars\">%s %d / %d</p></header>\n"
                    .formatted(sector.number(), sector.config().rules().name().toLowerCase(java.util.Locale.ROOT), sector.title(),
                            Html.STAR, progress.stars(sector), 3 * Sector.LEVELS_EACH));
            sectors.append("<p class=\"blurb\">").append(sector.blurb()).append("</p>\n<ol class=\"track\">\n");
            for (Level level : Levels.of(sector)) sectors.append(node(level, progress, level == current));
            sectors.append("</ol>\n</section>\n");
        }
        return Html.page("""
                <main class="campaign">
                <header class="campaign-top">
                <a class="button" href="/">Home</a>
                <div><p class="kicker">Campaign</p><h1>Blackwater Station</h1></div>
                <p class="total">%s <strong>%d</strong> / %d stars</p>
                %s
                </header>
                <p id="campaign-message" class="error" role="alert">%s</p>
                <p class="how">Clear a level to open the next. Stars: escape, beat the time, and finish with as much power as the AI.</p>
                %s
                </main>
                """.formatted(Html.STAR, progress.stars(), 3 * Levels.all().size(), AccountPages.corner(me), Html.escape(message), sectors));
    }

    private static String node(Level level, Progress progress, boolean current) {
        boolean open = progress.unlocked(level);
        int stars = progress.best(level).map(Progress.Best::stars).orElse(0);
        String starMarks = java.util.stream.IntStream.range(0, 3)
                .mapToObj(i -> "<i class=\"" + (i < stars ? "on" : "off") + "\"></i>").collect(Collectors.joining());
        String label = "Level %s%s%s".formatted(level.id(), open ? "" : ", locked", progress.cleared(level) ? ", " + stars + " of 3 stars" : "");
        return """
                <li class="node%s%s"><form method="post" action="/campaign/%s"><button aria-label="%s"%s>
                <span class="node-id">%s</span><span class="node-stars" aria-hidden="true">%s</span></button></form></li>
                """.formatted(progress.cleared(level) ? " cleared" : "", current ? " current" : "", level.id(), label,
                open ? "" : " disabled", open ? level.id() : Html.LOCK, starMarks);
    }
}
