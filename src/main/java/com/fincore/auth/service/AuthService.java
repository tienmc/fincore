package com.fincore.auth.service;

import com.fincore.auth.dto.request.LoginRequest;
import com.fincore.auth.dto.request.RegisterRequest;
import com.fincore.auth.dto.response.LoginResponse;
import com.fincore.auth.exception.InvalidCredentialsException;
import com.fincore.auth.security.JwtService;
import com.fincore.user.dto.response.UserResponse;
import com.fincore.user.service.EmailVerificationService;
import com.fincore.user.service.UserService;
import com.fincore.user.service.UserService.LoginCredentials;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();
    private static final String DUMMY_PASSWORD_HASH = PASSWORD_ENCODER.encode("unused-login-password");

    private final UserService userService;
    private final JwtService jwtService;
    private final ObjectProvider<EmailVerificationService> emailVerification;

    public UserResponse register(RegisterRequest request) {
        userService.ensureEmailAvailable(request.email());
        String passwordHash = PASSWORD_ENCODER.encode(request.password());
        return userService.createUser(request.email(), passwordHash);
    }

    public Optional<LoginResponse> login(LoginRequest request) {
        LoginCredentials credentials = userService.findLoginCredentials(request.email()).orElse(null);
        String passwordHash = credentials == null ? DUMMY_PASSWORD_HASH : credentials.passwordHash();
        boolean passwordMatches = PASSWORD_ENCODER.matches(request.password(), passwordHash);

        if (credentials == null || !passwordMatches) {
            throw new InvalidCredentialsException();
        }

        EmailVerificationService verification = emailVerification.getIfAvailable();
        if (verification != null && !credentials.verified()) {
            if (request.otp() != null) {
                verification.verifyCode(credentials.userId(), request.otp());
            } else if (verification.sendCode(credentials.userId())) {
                return Optional.empty();
            }
        }

        return Optional.of(jwtService.issueAccessToken(credentials.userId(), credentials.role()));
    }
}
