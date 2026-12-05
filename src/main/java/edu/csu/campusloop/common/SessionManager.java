package edu.csu.campusloop.common;

import edu.csu.campusloop.entity.User;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class SessionManager implements HttpSessionListener {
    private static final String PRINCIPAL = SessionManager.class.getName() + ".principal";
    private static final String CSRF = SessionManager.class.getName() + ".csrf";
    private final SecureRandom random = new SecureRandom();
    private final ConcurrentHashMap<HttpSession, Integer> signedIn = new ConcurrentHashMap<>();

    public UserContext.Principal principal(HttpServletRequest request) {
        return (UserContext.Principal) attribute(request, PRINCIPAL);
    }

    public UserContext.Principal remember(HttpServletRequest request, User user) {
        var principal = new UserContext.Principal(user.id, Role.fromCode(user.role), user.campus,
                user.clubId, user.verifyStatus);
        var session = request.getSession(false);
        BizException.isTrue(session != null, ResultCode.NOT_LOGIN);
        try {
            session.setAttribute(PRINCIPAL, principal);
        } catch (IllegalStateException expired) {
            throw new BizException(ResultCode.NOT_LOGIN);
        }
        return principal;
    }

    public void login(HttpServletRequest request, User user) {
        rotate(request);
        signedIn.put(request.getSession(false), user.id);
        remember(request, user);
    }

    public void rotate(HttpServletRequest request) {
        request.getSession();
        request.changeSessionId();
        request.getSession().removeAttribute(CSRF);
        csrfToken(request);
    }

    public void logout(HttpServletRequest request, HttpServletResponse response) {
        var session = request.getSession(false);
        if (session != null) {
            invalidate(session);
        }
        var config = request.getServletContext().getSessionCookieConfig();
        var cookie = new Cookie(config.getName() == null ? "JSESSIONID" : config.getName(), "");
        String defaultPath = request.getContextPath().isEmpty() ? "/" : request.getContextPath();
        cookie.setPath(config.getPath() == null ? defaultPath : config.getPath());
        if (config.getDomain() != null) {
            cookie.setDomain(config.getDomain());
        }
        cookie.setHttpOnly(true);
        cookie.setSecure(config.isSecure() || request.isSecure());
        cookie.setAttribute("SameSite", "Lax");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
    }

    public void invalidateUser(Integer userId) {
        signedIn.forEach((session, owner) -> {
            if (userId.equals(owner)) {
                invalidate(session);
            }
        });
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent event) {
        signedIn.remove(event.getSession());
    }

    private void invalidate(HttpSession session) {
        try {
            session.invalidate();
        } catch (IllegalStateException expired) {
            // Another request or the container already ended the session.
        } finally {
            signedIn.remove(session);
        }
    }

    public String csrfToken(HttpServletRequest request) {
        var session = request.getSession();
        synchronized (session) {
            String existing = (String) session.getAttribute(CSRF);
            if (existing != null) {
                return existing;
            }
            byte[] bytes = new byte[32];
            random.nextBytes(bytes);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            session.setAttribute(CSRF, token);
            return token;
        }
    }

    public String existingCsrf(HttpServletRequest request) {
        return (String) attribute(request, CSRF);
    }

    private Object attribute(HttpServletRequest request, String key) {
        var session = request.getSession(false);
        try {
            return session == null ? null : session.getAttribute(key);
        } catch (IllegalStateException expired) {
            return null;
        }
    }
}
