package com.blackwater.web;

import com.blackwater.engine.*;
import java.net.URI;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

/** The website. Every action is a form post that redirects back to the game page. */
@Controller
class PageController {
    private final GameService games;

    PageController(GameService games) {
        this.games = games;
    }

    @GetMapping("/")
    ResponseEntity<String> home(@RequestParam(name = "run", defaultValue = "") String run,
                                @RequestHeader(name = "Referer", required = false) String referer,
                                jakarta.servlet.http.HttpServletRequest request) {
        return html(HttpStatus.OK, HomePage.render("", "", games.resumable(run) ? run : null, !fromHere(referer, request)));
    }

    /** True if the visitor came from another page of this site, so the intro has already been seen. */
    private static boolean fromHere(String referer, jakarta.servlet.http.HttpServletRequest request) {
        try {
            return referer != null && request.getServerName().equalsIgnoreCase(URI.create(referer).getHost());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    @PostMapping("/play")
    ResponseEntity<String> start(@RequestParam(name = "seed", defaultValue = "") String seed,
                                 @RequestParam(name = "mode", defaultValue = "normal") String mode) {
        String text = seed.strip();
        Ruleset rules = GameService.rules(mode);
        try {
            return redirect("/play/" + games.create(text.isEmpty() ? null : Long.valueOf(text), rules).id());
        } catch (NumberFormatException | BadRequestException e) {
            return html(HttpStatus.BAD_REQUEST, HomePage.render("Use a whole number from 0 to " + GameService.MAX_SEED + ", or leave it empty.", seed, null));
        } catch (TooManyGamesException e) {
            return html(HttpStatus.SERVICE_UNAVAILABLE, HomePage.render(e.getMessage(), seed, null));
        }
    }

    @PostMapping("/tutorial")
    ResponseEntity<String> tutorial(@RequestParam(name = "mode", defaultValue = "normal") String mode) {
        try {
            return redirect("/play/" + games.createTutorial(GameService.rules(mode)).id());
        } catch (TooManyGamesException e) {
            return html(HttpStatus.SERVICE_UNAVAILABLE, HomePage.render(e.getMessage(), "", null));
        }
    }

    @GetMapping("/play/{id}")
    ResponseEntity<String> play(@PathVariable("id") String id, @RequestParam(name = "mode", defaultValue = "move") String mode,
                                @RequestParam(name = "reveal", defaultValue = "false") boolean reveal) {
        return html(HttpStatus.OK, GamePage.render(games.page(id), Mode.of(mode), reveal));
    }

    @PostMapping("/play/{id}/move")
    ResponseEntity<String> move(@PathVariable("id") String id, @RequestParam("room") int room,
                                  @RequestParam(name = "turn", required = false) Integer turn) {
        return act(id, turn, Mode.MOVE, () -> games.apply(id, new Action.Move(room)));
    }

    @PostMapping("/play/{id}/scan")
    ResponseEntity<String> scan(@PathVariable("id") String id, @RequestParam("room") int room,
                                  @RequestParam(name = "turn", required = false) Integer turn) {
        return act(id, turn, Mode.MOVE, () -> games.apply(id, new Action.Scan(room)));
    }

    @PostMapping("/play/{id}/brace")
    ResponseEntity<String> brace(@PathVariable("id") String id, @RequestParam("room") int room,
                                  @RequestParam(name = "turn", required = false) Integer turn) {
        return act(id, turn, Mode.MOVE, () -> games.apply(id, new Action.Brace(room)));
    }

    @PostMapping("/play/{id}/mark")
    ResponseEntity<String> mark(@PathVariable("id") String id, @RequestParam("room") int room,
                                  @RequestParam(name = "turn", required = false) Integer turn) {
        return act(id, turn, Mode.MARK, () -> games.toggleMark(id, room));
    }

    @PostMapping("/play/{id}/ping")
    ResponseEntity<String> ping(@PathVariable("id") String id, @RequestParam(name = "turn", required = false) Integer turn) {
        return act(id, turn, Mode.MOVE, () -> games.apply(id, new Action.Ping()));
    }

    @PostMapping("/play/{id}/risks")
    ResponseEntity<String> risks(@PathVariable("id") String id, @RequestParam(name = "turn", required = false) Integer turn) {
        return act(id, turn, Mode.MOVE, () -> games.toggleRiskMap(id));
    }

    @PostMapping("/play/{id}/autoplay")
    ResponseEntity<String> autoplay(@PathVariable("id") String id, @RequestParam("speed") String speed,
                                      @RequestParam(name = "turn", required = false) Integer turn) {
        return act(id, turn, Mode.MOVE, () -> games.autoplay(id, Autoplay.of(speed).orElse(null)));
    }

    @PostMapping("/play/{id}/agent")
    ResponseEntity<String> agent(@PathVariable("id") String id, @RequestParam(name = "turn", required = false) Integer turn) {
        return act(id, turn, Mode.MOVE, () -> games.agentStep(id));
    }

    /**
     * Applies an action and answers with the new page straight away, saving the round trip a redirect would cost.
     * A click from an out-of-date page, such as a double click or a resubmitted form, only shows the current page.
     */
    private ResponseEntity<String> act(String id, Integer turn, Mode next, Runnable action) {
        if (games.isCurrent(id, turn)) {
            try {
                action.run();
            } catch (IllegalActionException e) {
                games.say(id, e.getMessage());
            }
        }
        return html(HttpStatus.OK, GamePage.render(games.page(id), next, false));
    }

    @ExceptionHandler(GameNotFoundException.class)
    ResponseEntity<String> missing() {
        return html(HttpStatus.NOT_FOUND, HomePage.render("That run has expired or the server was restarted. Start a new one.", "", null));
    }

    private static ResponseEntity<String> html(HttpStatus status, String body) {
        return ResponseEntity.status(status).contentType(new MediaType("text", "html", java.nio.charset.StandardCharsets.UTF_8))
                .cacheControl(CacheControl.noStore()).body(body);
    }

    private static ResponseEntity<String> redirect(String to) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create(to)).build();
    }
}
