package com.blackwater.web;

import com.blackwater.campaign.Progress;
import jakarta.servlet.http.HttpSession;

/** Where a visitor's campaign progress lives. Guests keep it in their browser session. */
final class Visitor {
    private static final String KEY = "progress";

    private Visitor() {}

    static Progress progress(HttpSession session) {
        Object stored = session.getAttribute(KEY);
        if (stored instanceof Progress p) return p;
        Progress fresh = new Progress();
        session.setAttribute(KEY, fresh);
        return fresh;
    }

    /** Stores it again so session stores that copy attributes notice the change. */
    static void save(HttpSession session, Progress progress) {
        session.setAttribute(KEY, progress);
    }
}
