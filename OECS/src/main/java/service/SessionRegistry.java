package service;

import jakarta.servlet.http.HttpSession;
import java.util.concurrent.ConcurrentHashMap;

public final class SessionRegistry {

    private static final ConcurrentHashMap<Integer, HttpSession> sessions
            = new ConcurrentHashMap<>();

    private SessionRegistry() {
    }

    public static void register(int accountId, HttpSession session) {
        HttpSession oldSession = sessions.put(accountId, session);

        if (oldSession != null && oldSession != session) {
            try {
                oldSession.invalidate();
            } catch (IllegalStateException e) {
            }
        }

        try {
            if (session.getAttribute("loggedInUser") == null) {
                sessions.remove(accountId, session);
            }
        } catch (IllegalStateException e) {
            sessions.remove(accountId, session);
        }
    }

    public static boolean isCurrent(int accountId, HttpSession session) {
        return session != null && sessions.get(accountId) == session;
    }

    public static void remove(int accountId, HttpSession session) {
        sessions.remove(accountId, session);
    }
}
