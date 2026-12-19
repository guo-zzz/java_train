package edu.csu.campusloop.common;

import edu.csu.campusloop.mapper.UserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

@Component
public class AuthInterceptor implements AsyncHandlerInterceptor {
    private static final Set<String> AUTH_ENTRY_POINTS = Set.of("/api/login", "/api/auth/code", "/api/auth/register");
    private final SessionManager sessions;
    private final UserMapper users;
    private final Set<String> publicPaths;

    public AuthInterceptor(SessionManager sessions, UserMapper users,
                           @Value("${campus-loop.auth.white-list}") String publicPaths) {
        this.sessions = sessions;
        this.users = users;
        this.publicPaths = Set.copyOf(Arrays.stream(publicPaths.split(",")).map(String::trim).toList());
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        UserContext.clear();
        String path = request.getRequestURI().substring(request.getContextPath().length());
        String verb = request.getMethod();
        boolean publicPath = path.equals("/") || path.equals("/home") || path.startsWith("/pages/")
                || publicPaths.contains(path) && (AUTH_ENTRY_POINTS.contains(path)
                        ? verb.equals("POST") : verb.equals("GET") || verb.equals("HEAD"));
        if (publicPath && (path.equals("/api/health") || AUTH_ENTRY_POINTS.contains(path))) {
            return true;
        }

        var sessionUser = sessions.principal(request);
        var account = sessionUser == null ? null : users.findSessionUser(sessionUser.userId());
        if (account != null && Integer.valueOf(Statuses.User.ENABLED.code()).equals(account.status)) {
            UserContext.bind(sessions.remember(request, account));
        } else if (sessionUser != null) {
            sessions.logout(request, response);
            BizException.isTrue(publicPath, account == null ? ResultCode.NOT_LOGIN : ResultCode.ACCOUNT_DISABLED);
        }
        if (!publicPath) {
            UserContext.require();
        }

        try {
            if (!(handler instanceof HandlerMethod method)) {
                return true;
            }
            RequireRole allowed = method.getMethodAnnotation(RequireRole.class);
            if (allowed == null) {
                allowed = AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), RequireRole.class);
            }
            if (allowed != null) {
                Role role = UserContext.require().role();
                BizException.isTrue(Arrays.asList(allowed.value()).contains(role), ResultCode.FORBIDDEN);
            }
            return true;
        } catch (RuntimeException failure) {
            UserContext.clear();
            throw failure;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception error) {
        UserContext.clear();
    }

    @Override
    public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response, Object handler) {
        UserContext.clear();
    }
}
