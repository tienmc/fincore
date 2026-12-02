package com.fincore.auth.service;

import com.fincore.auth.dto.request.RegisterRequest;
import com.fincore.auth.dto.response.UserResponse;
import com.fincore.auth.entity.User;
import com.fincore.auth.exception.UserAlreadyExistsException;
import com.fincore.auth.mapper.UserMapper;
import com.fincore.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.hibernate.exception.ConstraintViolationException;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new UserAlreadyExistsException("Email is already registered");
        }

        User user = userMapper.toEntity(request);
        user.setRole("USER");
        user.setPasswordHash(PASSWORD_ENCODER.encode(request.password()));
        try {
            User savedUser = userRepository.saveAndFlush(user);
            return userMapper.toResponse(savedUser);
        } catch (DataIntegrityViolationException exception) {
            for (Throwable cause = exception.getCause(); cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && "users_email_unique".equals(violation.getConstraintName())) {
                    throw new UserAlreadyExistsException("Email is already registered");
                }
            }
            throw exception;
        }
    }
}
