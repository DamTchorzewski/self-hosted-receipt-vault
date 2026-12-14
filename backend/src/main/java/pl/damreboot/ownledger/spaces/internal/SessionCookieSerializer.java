package pl.damreboot.ownledger.spaces.internal;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;
import org.springframework.stereotype.Component;

/**
 * The session cookie: {@code HttpOnly; SameSite=Lax; Path=/}. Over HTTPS (directly or behind a proxy that sends
 * {@code X-Forwarded-Proto}) it is {@code __Host-ownledger_session} and {@code Secure}, as standards/security.md asks;
 * over plain HTTP on a home network a browser would drop such a cookie, so it is {@code ownledger_session} there.
 */
@Component
class SessionCookieSerializer implements CookieSerializer {

    static final String SECURE_NAME = "__Host-ownledger_session";
    static final String PLAIN_NAME = "ownledger_session";

    private final DefaultCookieSerializer secure = serializer(SECURE_NAME, true);
    private final DefaultCookieSerializer plain = serializer(PLAIN_NAME, false);

    @Override
    public void writeCookieValue(CookieValue value) {
        pick(value.getRequest()).writeCookieValue(value);
    }

    @Override
    public List<String> readCookieValues(HttpServletRequest request) {
        return pick(request).readCookieValues(request);
    }

    private DefaultCookieSerializer pick(HttpServletRequest request) {
        return request.isSecure() ? secure : plain;
    }

    private static DefaultCookieSerializer serializer(String name, boolean secure) {
        var serializer = new DefaultCookieSerializer();
        serializer.setCookieName(name);
        serializer.setCookiePath("/");
        serializer.setUseHttpOnlyCookie(true);
        serializer.setUseSecureCookie(secure);
        serializer.setSameSite("Lax");
        // The session id is a random UUID already; Base64 adds nothing a reader of the cookie needs.
        serializer.setUseBase64Encoding(false);
        return serializer;
    }
}
