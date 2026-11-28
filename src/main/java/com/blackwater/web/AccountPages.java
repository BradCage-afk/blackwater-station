package com.blackwater.web;

import com.blackwater.account.Player;
import com.blackwater.campaign.*;
import java.util.stream.Collectors;

/** Sign-in, sign-up, nickname and profile pages. */
final class AccountPages {
    private AccountPages() {}

    /** A rank for every 18 stars or so; 90 is everything. */
    static String rank(int stars) {
        if (stars >= 80) return "Abyss Pilot";
        if (stars >= 55) return "Navigator";
        if (stars >= 30) return "Pilot";
        if (stars >= 10) return "Diver";
        return "Cadet";
    }

    /** The account corner shown at the top of the home and campaign pages. */
    static String corner(Player me) {
        return me == null ? "<nav class=\"account\"><a class=\"button\" href=\"/login\">Sign in</a></nav>"
                : "<nav class=\"account\"><a class=\"button\" href=\"/profile\"><span class=\"who\">" + Html.escape(me.nickname()) + "</span> Profile</a></nav>";
    }

    private static String shell(String title, String body) {
        return Html.page("""
                <main class="auth">
                <a class="back" href="/">Blackwater Station</a>
                <section class="auth-card">
                <h1>%s</h1>
                %s
                </section>
                </main>
                """.formatted(title, body));
    }

    private static String error(String message) {
        return message == null || message.isEmpty() ? "" : "<p class=\"error\" role=\"alert\">" + Html.escape(message) + "</p>";
    }

    static String login(boolean google, String message) {
        String googleButton = google ? """
                <a class="button google" href="/oauth2/authorization/google"><svg viewBox="0 0 24 24" aria-hidden="true"><path fill="#4285F4" d="M23 12.3c0-.8-.1-1.6-.2-2.3H12v4.4h6.2a5.3 5.3 0 0 1-2.3 3.5v2.9h3.7c2.2-2 3.4-5 3.4-8.5z"/><path fill="#34A853" d="M12 23.5c3.1 0 5.7-1 7.6-2.8l-3.7-2.9c-1 .7-2.4 1.1-3.9 1.1-3 0-5.5-2-6.4-4.7H1.8v3a11.5 11.5 0 0 0 10.2 6.3z"/><path fill="#FBBC05" d="M5.6 14.2a6.9 6.9 0 0 1 0-4.4v-3H1.8a11.5 11.5 0 0 0 0 10.4z"/><path fill="#EA4335" d="M12 4.6c1.7 0 3.2.6 4.4 1.7l3.3-3.3A11.5 11.5 0 0 0 1.8 6.8l3.8 3C6.5 6.6 9 4.6 12 4.6z"/></svg>Sign in with Google</a>
                <p class="or">or</p>
                """ : "";
        return shell("Sign in", error(message) + googleButton + """
                <form method="post" action="/login" class="stack">
                <label>Nickname <input name="nickname" autocomplete="username" required></label>
                <label>Password <input name="password" type="password" autocomplete="current-password" required></label>
                <button class="primary">Sign in</button>
                </form>
                <p class="alt">New here? <a href="/signup">Create an account</a>. Your guest progress comes with you.</p>
                """);
    }

    static String signup(String message, String nickname) {
        return shell("Create an account", error(message) + """
                <form method="post" action="/signup" class="stack">
                <label>Nickname <small>3 to 16 letters, numbers or underscores. Shown on leaderboards.</small>
                <input name="nickname" value="%s" autocomplete="username" required minlength="3" maxlength="16" pattern="[A-Za-z0-9_]{3,16}"></label>
                <label>Password <small>At least 8 characters.</small><input name="password" type="password" autocomplete="new-password" required minlength="8" maxlength="72"></label>
                <button class="primary">Create account</button>
                </form>
                <p class="alt">Already have one? <a href="/login">Sign in</a>.</p>
                """.formatted(Html.escape(nickname)));
    }

    static String nickname(String message, String nickname) {
        return shell("Pick a nickname", error(message) + """
                <p>This is the only thing other players will see.</p>
                <form method="post" action="/nickname" class="stack">
                <label>Nickname <small>3 to 16 letters, numbers or underscores.</small>
                <input name="nickname" value="%s" required minlength="3" maxlength="16" pattern="[A-Za-z0-9_]{3,16}"></label>
                <button class="primary">Continue</button>
                </form>
                """.formatted(Html.escape(nickname)));
    }

    static String profile(Player me, Progress progress) {
        int stars = progress.stars();
        long cleared = Levels.all().stream().filter(progress::cleared).count();
        String sectors = java.util.Arrays.stream(Sector.values()).map(s -> """
                <li class="sector-%d"><span>%s</span><span class="bar" aria-hidden="true"><i style="width:%d%%"></i></span><strong>%d / 18</strong></li>"""
                .formatted(s.number(), s.title(), Math.round(progress.stars(s) * 100f / 18), progress.stars(s))).collect(Collectors.joining("\n"));
        String bests = Levels.all().stream().filter(progress::cleared).map(l -> {
            Progress.Best b = progress.best(l).orElseThrow();
            return "<tr><td>%s</td><td>%s</td><td>%s</td><td>%d</td></tr>".formatted(l.id(), "★".repeat(b.stars()) + "☆".repeat(3 - b.stars()),
                    Html.clock(b.millis()), b.power());
        }).collect(Collectors.joining("\n"));
        return Html.page("""
                <main class="profile">
                <header class="campaign-top"><a class="button" href="/campaign">Campaign</a><div><p class="kicker">%s</p><h1>%s</h1></div>
                <p class="total">%s <strong>%d</strong> / 90 stars</p></header>
                <section class="stat-row">
                <div><span class="name">Levels cleared</span><strong>%d / 30</strong></div>
                <div><span class="name">Rank</span><strong>%s</strong></div>
                <div><span class="name">Next rank</span><strong>%s</strong></div>
                </section>
                <section><h2>Sectors</h2><ul class="sector-bars">%s</ul></section>
                <section><h2>Best results</h2>%s</section>
                <section class="danger-zone">
                <form method="post" action="/logout"><button>Sign out</button></form>
                <details><summary>Delete my account</summary>
                <form method="post" action="/account/delete" class="stack"><label><input type="checkbox" name="confirm" value="yes" required> Delete my nickname, progress and runs for good</label><button>Delete account</button></form>
                </details>
                </section>
                </main>
                """.formatted(rank(stars), Html.escape(me.nickname()), Html.STAR, stars, cleared, rank(stars), nextRank(stars), sectors,
                bests.isEmpty() ? "<p class=\"how\">No levels cleared yet. <a href=\"/campaign\">Start the campaign</a>.</p>"
                        : "<table class=\"bests\"><thead><tr><th>Level</th><th>Stars</th><th>Best time</th><th>Most power</th></tr></thead><tbody>" + bests + "</tbody></table>"));
    }

    private static String nextRank(int stars) {
        int[] steps = {10, 30, 55, 80};
        for (int step : steps) if (stars < step) return (step - stars) + " stars to " + rank(step);
        return "Top rank";
    }
}
