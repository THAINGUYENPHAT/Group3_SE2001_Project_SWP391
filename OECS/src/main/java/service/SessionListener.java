package service;

import jakarta.servlet.annotation.WebListener;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import model.Account;
import service.SessionRegistry;

@WebListener
public class SessionListener implements HttpSessionListener {

    @Override
    public void sessionDestroyed(HttpSessionEvent event) {
        HttpSession session = event.getSession();
        Object loggedInUser = session.getAttribute("loggedInUser");

        if (loggedInUser instanceof Account) {
            Account account = (Account) loggedInUser;
            SessionRegistry.remove(account.getAccountId(), session);
        }
    }
}
