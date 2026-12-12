package com.fincore.user.service;

import com.fincore.user.dto.response.UserResponse;
import com.fincore.user.entity.User;
import com.fincore.user.enums.Role;
import com.fincore.user.exception.UserAlreadyExistsException;
import com.fincore.user.mapper.UserMapper;
import com.fincore.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public void ensureEmailAvailable(String email) {
        if (userRepository.existsByEmail(email)) {
            throw new UserAlreadyExistsException("Email is already registered");
        }
    }

    @Transactional
    public UserResponse createUser(String email, String passwordHash) {
        User user = new User();
        user.setEmail(email);
        user.setRole(Role.USER);
        user.setPasswordHash(passwordHash);
        try {
            return userMapper.toResponse(userRepository.saveAndFlush(user));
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

    @Transactional(readOnly = true)
    public Optional<LoginCredentials> findLoginCredentials(String email) {
        return userRepository.findByEmail(email)
                .map(user -> new LoginCredentials(user.getId(), user.getRole().name(), user.getPasswordHash(),
                        user.isVerified()));
    }

    @Transactional(readOnly = true)
    public Optional<UserResponse> findById(UUID userId) {
        return userRepository.findById(userId).map(userMapper::toResponse);
    }

    public record LoginCredentials(UUID userId, String role, String passwordHash, boolean verified) {
        @Override
        public String toString() {
            return "LoginCredentials[userId=" + userId + ", role=" + role + "]";
        }
    }
}
