package com.library.web.controller;

import com.library.database.DatabaseManager;
import com.library.web.dto.ApiDtos.AuthStatusResponse;
import com.library.web.dto.ApiDtos.LoginRequest;
import com.library.web.security.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for admin login, logout, and session status checks.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final DatabaseManager databaseManager;

    public AuthController(AuthService authService, DatabaseManager databaseManager) {
        this.authService = authService;
        this.databaseManager = databaseManager;
    }

    @PostMapping("/login")
    public AuthStatusResponse login(@RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        HttpSession session = httpRequest.getSession(true);
        String username = authService.login(
                request != null ? request.username() : null,
                request != null ? request.password() : null,
                session
        );
        return new AuthStatusResponse(true, username, databaseManager.getEngine().getLabel());
    }

    @PostMapping("/logout")
    public AuthStatusResponse logout(HttpServletRequest httpRequest) {
        authService.logout(httpRequest.getSession(false));
        return new AuthStatusResponse(false, null, databaseManager.getEngine().getLabel());
    }

    @GetMapping("/me")
    public AuthStatusResponse me(HttpServletRequest httpRequest) {
        String user = authService.getAuthenticatedUser(httpRequest.getSession(false));
        return new AuthStatusResponse(user != null, user, databaseManager.getEngine().getLabel());
    }
}
