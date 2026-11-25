package com.blackwater.web;

import com.blackwater.engine.*;
import java.util.*;

/** Draws the station as SVG, with a real button over each room. */
final class MapRenderer {
    private static final int TOP = -30;
    private static final int WIDTH = 1000;
    private static final int HEIGHT = 1050;

    private final PageState page;
    private final PlayerView v;
    private final Mode mode;
    private final Set<Integer> safe;
    private final SortedMap<Integer, Hazard> hazards;
    private final StringBuilder out = new StringBuilder();

    /** Hazards the drone never entered or scanned are drawn only if the run is over and the player asked to see them. */
    MapRenderer(PageState page, Mode mode, boolean reveal) {
        this.page = page;
        this.v = page.view();
        this.mode = mode;
        this.hazards = new TreeMap<>(v.knownHazards());
        if (!reveal) hazards.keySet().removeIf(r -> !v.readings().containsKey(r) && !v.scanned().containsKey(r));
        this.safe = StationRules.knownSafe(v.map(), v.cores());
    }

    String render() {
        String state = switch (v.status()) {
            case ACTIVE -> "";
            case ESCAPED -> " won";
            default -> " lost";
        };
        add("<form id=\"board\" class=\"board%s%s\" method=\"post\" action=\"/play/%s/%s#board\" aria-label=\"Station map\">%s\n",
                state, mode == Mode.MOVE ? "" : " choosing", page.id(), mode.path(), GamePage.turn(page));
        drawMap();
        for (Room room : v.map().rooms()) drawButton(room);
        return out.append("</form>\n").toString();
    }

    /** The drawing alone, for decoration. */
    String picture() {
        drawMap();
        return out.toString();
    }

    private void drawMap() {
        Room here = v.map().rooms().get(v.position());
        Room from = page.cameFrom() == null ? here : v.map().rooms().get(page.cameFrom());
        add("<svg viewBox=\"0 %d %d %d\" aria-hidden=\"true\" style=\"--dx:%dpx;--dy:%dpx\">\n", TOP, WIDTH, HEIGHT,
                from.x() - here.x(), from.y() - here.y());
        add("<defs><radialGradient id=\"lamp-glow\"><stop class=\"glow-in\" offset=\"0\"/><stop class=\"glow-out\" offset=\"1\"/></radialGradient></defs>\n");
        add("<g class=\"travel\"><circle class=\"halo\" cx=\"%d\" cy=\"%d\" r=\"330\" fill=\"url(#lamp-glow)\"/></g>\n", here.x(), here.y());
        for (Room a : v.map().rooms()) {
            for (int id : a.neighbours().tailSet(a.id())) {
                Room b = v.map().rooms().get(id);
                boolean seen = v.readings().containsKey(a.id()) || v.readings().containsKey(id);
                add("<line class=\"hull\" x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\"/>\n", a.x(), a.y(), b.x(), b.y());
                add("<line class=\"corridor%s\" x1=\"%d\" y1=\"%d\" x2=\"%d\" y2=\"%d\"/>\n", seen ? " seen" : "", a.x(), a.y(), b.x(), b.y());
            }
        }
        if (page.pinged()) {
            add("<circle class=\"sonar-ring\" cx=\"%d\" cy=\"%d\" r=\"480\" style=\"transform-origin:%dpx %dpx\"/>\n", here.x(), here.y(), here.x(), here.y());
        }
        for (Room room : v.map().rooms()) drawRoom(room);
        add("<g class=\"travel\"><circle class=\"drone-ring\" cx=\"%d\" cy=\"%d\" r=\"54\"/></g>\n</svg>\n", here.x(), here.y());
    }

    private void drawRoom(Room room) {
        int id = room.id();
        boolean here = id == v.position();
        Hazard hazard = hazards.get(id);
        add("<g class=\"room %s%s%s\" transform=\"translate(%d %d)\">", knowledge(id), allowed(id) ? " can" : "", here ? " here" : "", room.x(), room.y());
        OptionalDouble risk = risk(id);
        if (id == 0) add("<rect class=\"shape\" x=\"-42\" y=\"-42\" width=\"84\" height=\"84\"/>");
        else add("<circle class=\"shape%s\" r=\"42\"/><circle class=\"inner\" r=\"34\"/>", risk.isEmpty() ? "" : " heat-" + Math.min(4, (int) (risk.getAsDouble() * 5)));
        if (hazard != null) symbol(symbolOf(hazard), 0, -2, 46, "hazard");
        boolean counting = v.config().rules() == Ruleset.NORMAL;
        Percepts reading = v.readings().get(id);
        if (counting) {
            text(0, -60, "label", room.label());
            if (reading != null && hazard == null) text(0, 18, "number count", String.valueOf(reading.count()));
        } else {
            text(0, hazard == null ? 14 : -66, hazard == null ? "number" : "number small", id == 0 ? "" : room.label());
            if (id == 0) text(0, -62, "label", "Airlock");
        }
        if (page.step() != null && Integer.valueOf(id).equals(page.step().room())) add("<circle class=\"target\" r=\"92\"/>");
        if (v.cores().contains(id)) {
            add("<path class=\"core%s\" d=\"M-46-66 L-28-48 L-46-30 L-64-48 Z\"/>", v.collected().contains(id) ? " taken" : "");
        }
        if (knowledge(id).equals("safe")) symbol("sym-tick", 46, 44, 34, "badge-safe");
        if (knowledge(id).equals("suspected")) text(46, 56, "question", "?");
        if (v.braced().contains(id)) add("<path class=\"crossbar\" d=\"M-42 30 L42 30\"/>");
        if (v.pings().containsKey(id)) {
            int x = id == 0 ? 66 : 46;
            int y = id == 0 ? -14 : -46;
            add("<circle class=\"ping-badge\" cx=\"%d\" cy=\"%d\" r=\"23\"/>", x, y);
            text(x, y + 11, "ping-count", String.valueOf(v.pings().get(id)));
        }
        if (risk.isPresent()) text(0, counting ? 12 : 80, "risk", percent(risk.getAsDouble()));
        if (reading != null && !counting) drawReading(Wording.felt(reading));
        add("</g>\n");
    }

    /** The AI's exact risk for a room nobody knows about yet, when the risk map is on. */
    private OptionalDouble risk(int id) {
        boolean unsure = knowledge(id).equals("unknown") || knowledge(id).equals("suspected");
        return page.risks() == null || !unsure ? OptionalDouble.empty() : OptionalDouble.of(page.risks().rooms().get(id).risk());
    }

    /** 0% and 100% are shown only when certain. */
    private static String percent(double risk) {
        long rounded = Math.round(risk * 100);
        if (risk > 0 && rounded == 0) return "&lt;1%";
        if (risk < 1 && rounded == 100) return "&gt;99%";
        return rounded + "%";
    }

    private void drawReading(List<String> felt) {
        if (felt.isEmpty()) {
            text(0, 80, "label", "quiet");
            return;
        }
        add("<rect class=\"backing\" x=\"%d\" y=\"56\" width=\"%d\" height=\"38\"/>", -21 * felt.size(), 42 * felt.size());
        for (int i = 0; i < felt.size(); i++) symbol("sym-" + felt.get(i), 42 * i - 21 * (felt.size() - 1), 74, 38, "reading");
    }

    private void drawButton(Room room) {
        int id = room.id();
        StringJoiner label = new StringJoiner(", ").add(Wording.room(v.map(), id)).add(words(id));
        if (v.cores().contains(id)) label.add(v.collected().contains(id) ? "core recovered" : "holds a core");
        if (risk(id).isPresent()) label.add("risk " + percent(risk(id).getAsDouble()));
        if (v.pings().containsKey(id)) label.add("sonar " + v.pings().get(id));
        if (id == v.position()) label.add("drone is here");
        else if (v.map().neighbours(v.position()).contains(id)) label.add("adjacent");
        add("<button class=\"spot\" name=\"room\" value=\"%d\" style=\"left:%.2f%%;top:%.2f%%\" aria-label=\"%s\"%s></button>\n", id,
                100.0 * room.x() / WIDTH, 100.0 * (room.y() - TOP) / HEIGHT, label, allowed(id) ? "" : " disabled");
    }

    boolean allowed(int id) {
        return page.autoplay() == null && mode.allows(v, safe, id);
    }

    boolean anyAllowed() {
        return v.map().rooms().stream().anyMatch(r -> allowed(r.id()));
    }

    private String knowledge(int id) {
        if (hazards.containsKey(id)) return "danger";
        if (v.readings().containsKey(id)) return "visited";
        if (v.braced().contains(id)) return "braced";
        if (safe.contains(id) || v.scanned().containsKey(id)) return "safe";
        return page.marks().contains(id) ? "suspected" : "unknown";
    }

    private String words(int id) {
        return switch (knowledge(id)) {
            case "danger" -> Wording.hazard(hazards.get(id));
            case "visited" -> "visited, " + Wording.reading(v.readings().get(id));
            case "braced" -> "braced, safe to enter";
            case "safe" -> "known safe";
            case "suspected" -> "marked as suspected";
            default -> "unknown";
        };
    }

    private static String symbolOf(Hazard hazard) {
        return switch (hazard) {
            case BREACH -> "sym-pressure";
            case LIVE_CABLE -> "sym-static";
            case UNSTABLE_CHAMBER -> "sym-vibration";
            case FLOODED -> "sym-pressure";
        };
    }

    private void symbol(String id, int x, int y, int size, String css) {
        add("<use class=\"%s\" href=\"#%s\" x=\"%d\" y=\"%d\" width=\"%d\" height=\"%d\"/>", css, id, x - size / 2, y - size / 2, size, size);
    }

    private void text(int x, int y, String css, String text) {
        add("<text class=\"%s\" x=\"%d\" y=\"%d\">%s</text>", css, x, y, text);
    }

    private void add(String format, Object... values) {
        out.append(values.length == 0 ? format : String.format(Locale.ROOT, format, values));
    }
}
