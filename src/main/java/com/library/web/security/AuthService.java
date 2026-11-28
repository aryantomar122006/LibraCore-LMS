package com.library.web.security;

import com.library.util.LibraryException;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Handles environment-configured admin credentials and HTTP session state.
 */
@Service
public class AuthService {

    public static final String SESSION_ADMIN_KEY = "LIBRACORE_ADMIN_USER";
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final String configuredUsername;
    private final String configuredPassword;

    public AuthService(@Value("${app.admin.username:admin}") String configuredUsername,
                       @Value("${app.admin.password:admin123}") String configuredPassword) {
        this.configuredUsername = configuredUsername == null ? "admin" : configuredUsername.trim();
        this.configuredPassword = configuredPassword == null ? "" : configuredPassword;
        if ("admin123".equals(this.configuredPassword)) {
            log.warn("Using default local ADMIN_PASSWORD. Override ADMIN_USERNAME and ADMIN_PASSWORD environment variables in production.");
        }
    }

    public String login(String username, String password, HttpSession session) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new LibraryException("Username and password are required.");
        }
        boolean userMatches = constantTimeEquals(configuredUsername, username.trim());
        boolean passMatches = constantTimeEquals(configuredPassword, password);
        if (!userMatches || !passMatches) {
            throw new LibraryException("Invalid admin username or password.");
        }
        session.setAttribute(SESSION_ADMIN_KEY, configuredUsername);
        return configuredUsername;
    }

    public void logout(HttpSession session) {
        if (session != null) {
            session.invalidate();
        }
    }

    public String getAuthenticatedUser(HttpSession session) {
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(SESSION_ADMIN_KEY);
        return value instanceof String str ? str : null;
    }

    public boolean isAuthenticated(HttpSession session) {
        return getAuthenticatedUser(session) != null;
    }

    private boolean constantTimeEquals(String expected, String actual) {
        byte[] a = expected.getBytes(StandardCharsets.UTF_8);
        byte[] b = actual.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }
}
