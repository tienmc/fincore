package com.fincore.auth.service;

import com.fincore.auth.dto.request.LoginRequest;
import com.fincore.auth.dto.request.RegisterRequest;
import com.fincore.auth.dto.response.LoginResponse;
import com.fincore.auth.exception.InvalidCredentialsException;
import com.fincore.auth.security.JwtService;
import com.fincore.user.dto.response.UserResponse;
import com.fincore.user.service.UserService;
import com.fincore.user.service.UserService.LoginCredentials;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();
    private static final String DUMMY_PASSWORD_HASH = PASSWORD_ENCODER.encode("unused-login-password");

    private final UserService userService;
    private final JwtService jwtService;

    public UserResponse register(RegisterRequest request) {
        userService.ensureEmailAvailable(request.email());
        String passwordHash = PASSWORD_ENCODER.encode(request.password());
        return userService.createUser(request.email(), passwordHash);
    }

    public LoginResponse login(LoginRequest request) {
        LoginCredentials credentials = userService.findLoginCredentials(request.email()).orElse(null);
        String passwordHash = credentials == null ? DUMMY_PASSWORD_HASH : credentials.passwordHash();
        boolean passwordMatches = PASSWORD_ENCODER.matches(request.password(), passwordHash);

        if (credentials == null || !passwordMatches) {
            throw new InvalidCredentialsException();
        }

        return jwtService.issueAccessToken(credentials.userId(), credentials.role());
    }
}
