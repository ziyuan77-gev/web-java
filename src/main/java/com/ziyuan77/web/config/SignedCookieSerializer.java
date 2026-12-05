package com.ziyuan77.web.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.session.web.http.CookieSerializer;

/**
 * Writes {@code session=<id>.<hmac>} cookies, i.e. the exact same tamper
 * protection Flask applies to its signed session cookie.  The HMAC key is
 * {@code app.secret-key} (the counterpart of {@code SECRET_KEY}).
 */
public class SignedCookieSerializer implements CookieSerializer {

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final String cookieName;
    private final String cookiePath;
    private final boolean httpOnly;
    private final String sameSite;
    private final byte[] key;

    public SignedCookieSerializer(String cookieName, String cookiePath, boolean httpOnly,
                                  String sameSite, String secret) {
        this.cookieName = cookieName;
        this.cookiePath = cookiePath;
        this.httpOnly = httpOnly;
        this.sameSite = sameSite;
        this.key = Objects.requireNonNull(secret, "secret").getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public void writeCookieValue(CookieValue cookieValue) {
        String sessionId = cookieValue.getCookieValue();
        Cookie cookie = new Cookie(cookieName, sessionId + "." + sign(sessionId));
        cookie.setPath(cookiePath);
        cookie.setHttpOnly(httpOnly);
        if (sameSite != null) {
            cookie.setAttribute("SameSite", sameSite);
        }
        int maxAge = cookieValue.getCookieMaxAge();
        if (maxAge >= 0) {
            cookie.setMaxAge(maxAge);
        }
        cookieValue.getResponse().addCookie(cookie);
    }

    @Override
    public List<String> readCookieValues(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return List.of();
        }
        for (Cookie cookie : cookies) {
            if (!cookieName.equals(cookie.getName())) {
                continue;
            }
            String raw = cookie.getValue();
            if (raw == null) {
                return List.of();
            }
            int separator = raw.lastIndexOf('.');
            if (separator <= 0) {
                return List.of();
            }
            String sessionId = raw.substring(0, separator);
            String signature = raw.substring(separator + 1);
            if (!MessageDigest.isEqual(signature.getBytes(StandardCharsets.UTF_8),
                    sign(sessionId).getBytes(StandardCharsets.UTF_8))) {
                return List.of();
            }
            return List.of(sessionId);
        }
        return List.of();
    }

    private String sign(String value) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(key, HMAC_ALGORITHM));
            byte[] digest = mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to sign session cookie", ex);
        }
    }
}
