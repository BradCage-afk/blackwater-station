package com.blackwater.account;

import com.blackwater.campaign.Progress;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.*;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.context.*;
import org.springframework.stereotype.Service;

/**
 * Who is playing, and where their progress lives. Guests keep progress in their session; signed-in
 * players keep it in the database, and a guest's progress is merged in when they sign in.
 */
@Service
public class Accounts implements UserDetailsService {
    static final String GUEST_PROGRESS = "progress";
    static final String GOOGLE_SUB = "pending-google";

    private final PlayerStore store;
    private final PasswordEncoder passwords;
    private final SecurityContextRepository contexts = new HttpSessionSecurityContextRepository();

    Accounts(PlayerStore store, PasswordEncoder passwords) {
        this.store = store;
        this.passwords = passwords;
    }

    @Override
    public UserDetails loadUserByUsername(String nickname) {
        return store.byNickname(nickname).filter(l -> l.passwordHash() != null)
                .map(l -> new PlayerDetails(l.player(), l.passwordHash()))
                .orElseThrow(() -> new UsernameNotFoundException("No such player"));
    }

    /** The signed-in player, if any. A Google sign-in counts once it has a nickname. */
    public Optional<Player> current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return Optional.empty();
        if (auth.getPrincipal() instanceof PlayerDetails d) return store.byId(d.player().id());
        if (auth.getPrincipal() instanceof OAuth2User user) return store.byGoogle(user.getName());
        return Optional.empty();
    }

    /** True for a Google sign-in that still needs a nickname. */
    public boolean needsNickname() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof OAuth2User user && store.byGoogle(user.getName()).isEmpty();
    }

    public Progress progress(HttpSession session) {
        return current().map(p -> store.progress(p.id())).orElseGet(() -> guestProgress(session));
    }

    /** Stores a finished campaign run. Guests only keep clears; players also keep the run itself. */
    public void record(HttpSession session, String levelId, boolean escaped, int stars, long millis, int power, boolean assisted) {
        Optional<Player> player = current();
        if (player.isPresent()) {
            store.recordRun(player.get().id(), levelId, escaped, stars, millis, power, assisted);
        } else if (escaped) {
            Progress progress = guestProgress(session);
            progress.record(levelId, new Progress.Best(stars, millis, power));
            session.setAttribute(GUEST_PROGRESS, progress);
        }
    }

    /** Problem with a sign-up, in words, or empty on success (and the player is then signed in). */
    public Optional<String> signUp(String nickname, String password, HttpServletRequest request, HttpServletResponse response) {
        Optional<String> problem = Nicknames.problem(nickname);
        if (problem.isPresent()) return problem;
        if (password == null || password.length() < 8 || password.length() > 72) return Optional.of("Use a password of 8 to 72 characters.");
        Optional<Player> created = store.create(nickname, null, passwords.encode(password));
        if (created.isEmpty()) return Optional.of("That nickname is taken.");
        signIn(created.get(), request, response);
        return Optional.empty();
    }

    /** Finishes a first Google sign-in by choosing a nickname. */
    public Optional<String> chooseNickname(String nickname, HttpServletRequest request, HttpServletResponse response) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OAuth2User user)) return Optional.of("Sign in with Google first.");
        Optional<String> problem = Nicknames.problem(nickname);
        if (problem.isPresent()) return problem;
        Optional<Player> created = store.create(nickname, user.getName(), null);
        if (created.isEmpty()) return Optional.of("That nickname is taken.");
        signIn(created.get(), request, response);
        return Optional.empty();
    }

    /** Signs a player in and merges anything they cleared as a guest. */
    void signIn(Player player, HttpServletRequest request, HttpServletResponse response) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(new PlayerDetails(player, null), null,
                List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_PLAYER"))));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        mergeGuest(request.getSession());
    }

    /** Moves guest progress into the signed-in player's record. */
    public void mergeGuest(HttpSession session) {
        Optional<Player> player = current();
        Object guest = session.getAttribute(GUEST_PROGRESS);
        if (player.isEmpty() || !(guest instanceof Progress p)) return;
        p.all().forEach((level, best) -> store.saveBest(player.get().id(), level, best));
        session.removeAttribute(GUEST_PROGRESS);
    }

    public void delete(Player player) {
        store.delete(player.id());
    }

    private static Progress guestProgress(HttpSession session) {
        if (session.getAttribute(GUEST_PROGRESS) instanceof Progress p) return p;
        return new Progress();
    }
}
