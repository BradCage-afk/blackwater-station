package com.blackwater.web;

import com.blackwater.account.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.*;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
class AccountController {
    private final Accounts accounts;
    private final boolean google;

    AccountController(Accounts accounts, ObjectProvider<ClientRegistrationRepository> google) {
        this.accounts = accounts;
        this.google = google.getIfAvailable() != null;
    }

    @GetMapping("/login")
    ResponseEntity<String> login(HttpServletRequest request) {
        if (accounts.current().isPresent()) return redirect("/profile");
        boolean failed = request.getQueryString() != null && request.getQueryString().startsWith("error");
        return html(HttpStatus.OK, AccountPages.login(google, failed ? "That nickname and password do not match." : ""));
    }

    @GetMapping("/signup")
    ResponseEntity<String> signup() {
        return html(HttpStatus.OK, AccountPages.signup("", ""));
    }

    @PostMapping("/signup")
    ResponseEntity<String> signup(@RequestParam(name = "nickname", defaultValue = "") String nickname,
                                  @RequestParam(name = "password", defaultValue = "") String password,
                                  HttpServletRequest request, HttpServletResponse response) {
        return accounts.signUp(nickname.strip(), password, request, response)
                .map(problem -> html(HttpStatus.BAD_REQUEST, AccountPages.signup(problem, nickname)))
                .orElseGet(() -> redirect("/campaign"));
    }

    @GetMapping("/nickname")
    ResponseEntity<String> nickname() {
        if (!accounts.needsNickname()) return redirect("/campaign");
        return html(HttpStatus.OK, AccountPages.nickname("", ""));
    }

    @PostMapping("/nickname")
    ResponseEntity<String> nickname(@RequestParam(name = "nickname", defaultValue = "") String nickname,
                                    HttpServletRequest request, HttpServletResponse response) {
        return accounts.chooseNickname(nickname.strip(), request, response)
                .map(problem -> html(HttpStatus.BAD_REQUEST, AccountPages.nickname(problem, nickname)))
                .orElseGet(() -> redirect("/campaign"));
    }

    @GetMapping("/profile")
    ResponseEntity<String> profile(HttpSession session) {
        return accounts.current().map(me -> html(HttpStatus.OK, AccountPages.profile(me, accounts.progress(session))))
                .orElseGet(() -> redirect(accounts.needsNickname() ? "/nickname" : "/login"));
    }

    @PostMapping("/account/delete")
    ResponseEntity<String> delete(@RequestParam(name = "confirm", defaultValue = "") String confirm, HttpServletRequest request) {
        var me = accounts.current();
        if (me.isEmpty()) return redirect("/login");
        if (!confirm.equals("yes")) return redirect("/profile");
        accounts.delete(me.get());
        request.getSession().invalidate();
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
        return redirect("/");
    }

    private static ResponseEntity<String> html(HttpStatus status, String body) {
        return ResponseEntity.status(status).contentType(new MediaType("text", "html", java.nio.charset.StandardCharsets.UTF_8))
                .cacheControl(CacheControl.noStore()).body(body);
    }

    private static ResponseEntity<String> redirect(String to) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(java.net.URI.create(to)).build();
    }
}
