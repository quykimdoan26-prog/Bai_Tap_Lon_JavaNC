package com.ucop.web;

import com.ucop.desktop.domain.Account;
import javax.servlet.http.HttpSession;

public final class WebSupport {
    public static final String USER = "ucopUser";
    private static final String NOTICE = "ucopNotice";
    private WebSupport() {}

    public static Account user(HttpSession session) {
        Object value = session.getAttribute(USER);
        return value instanceof Account ? (Account) value : null;
    }

    public static boolean hasRole(Account account, String... roles) {
        if (account == null || account.getRole() == null) return false;
        for (String role : roles) {
            if (role.equalsIgnoreCase(account.getRole().getRoleName())) return true;
        }
        return false;
    }

    public static void notice(HttpSession session, String type, String message) {
        session.setAttribute(NOTICE, new Notice(type, message));
    }

    public static Notice consumeNotice(HttpSession session) {
        Object value = session.getAttribute(NOTICE);
        session.removeAttribute(NOTICE);
        return value instanceof Notice ? (Notice) value : null;
    }

    public record Notice(String type, String message) {}
}
