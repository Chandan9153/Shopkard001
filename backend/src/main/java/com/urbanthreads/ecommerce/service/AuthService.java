package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.LoginRequest;
import com.urbanthreads.ecommerce.dto.RegisterRequest;
import com.urbanthreads.ecommerce.dto.UserResponse;
import com.urbanthreads.ecommerce.entity.JwtToken;
import com.urbanthreads.ecommerce.entity.Role;
import com.urbanthreads.ecommerce.entity.User;
import com.urbanthreads.ecommerce.repository.JwtTokenRepository;
import com.urbanthreads.ecommerce.repository.UserRepository;
import com.urbanthreads.ecommerce.security.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final JwtTokenRepository jwtTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(UserRepository userRepository,
                       JwtTokenRepository jwtTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.jwtTokenRepository = jwtTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String trimmedUsername = request.getUsername().trim();
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(trimmedUsername)) {
            throw new IllegalArgumentException("Username '" + trimmedUsername + "' is already taken");
        }
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new IllegalArgumentException("Email '" + normalizedEmail + "' is already registered");
        }

        // PRD Rule: Always save role as CUSTOMER. Never accept role from registration form.
        User user = new User();
        user.setUsername(trimmedUsername);
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.CUSTOMER);

        User savedUser = userRepository.save(user);

        // Never return password in response
        return toUserResponse(savedUser);
    }

    @Transactional
    public String login(LoginRequest request) {
        String identifier = request.getUsername().trim();
        User user = findByUsernameOrEmail(identifier);

        // Security rule from PRD: Show exact same error message for wrong username and wrong password
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Invalid username or password");
        }

        return issueTokenForUser(user);
    }

    @Transactional
    public String issueTokenForUsername(String username) {
        User user = getUserByUsername(username);
        return issueTokenForUser(user);
    }

    private String issueTokenForUser(User user) {
        String token = jwtUtil.generateToken(user.getUsername(), user.getRole().name());
        LocalDateTime expiresAt = jwtUtil.extractExpirationLocalDateTime(token);

        if (jwtTokenRepository.findFirstByToken(token).isEmpty()) {
            JwtToken jwtToken = new JwtToken(user, token, expiresAt);
            jwtTokenRepository.save(jwtToken);
        }

        return token;
    }

    private User findByUsernameOrEmail(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return null;
        }
        String trimmed = identifier.trim();
        return userRepository.findByUsername(trimmed)
                .or(() -> userRepository.findByUsernameIgnoreCase(trimmed))
                .or(() -> userRepository.findByEmailIgnoreCase(trimmed))
                .orElse(null);
    }

    @Transactional
    public void logout(String token) {
        if (token != null && !token.isEmpty()) {
            jwtTokenRepository.deleteByToken(token);
        }
    }

    @Transactional
    public String changePassword(String username, String currentPassword, String newPassword) {
        User user = getUserByUsername(username);
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("New password must have at least 6 characters");
        }
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new IllegalArgumentException("New password must be different from your current password");
        }
        updatePasswordForUser(user, newPassword);
        return issueTokenForUser(user);
    }

    @Transactional
    public void updatePasswordForUser(User user, String newPassword) {
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        userRepository.save(user);
        jwtTokenRepository.deleteByUser(user);
    }

    public User getUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + username));
    }

    public User getUserByIdentifierOrThrow(String identifier) {
        User user = findByUsernameOrEmail(identifier);
        if (user == null) {
            throw new IllegalArgumentException("No account found for that username or email");
        }
        return user;
    }

    public UserResponse getUserResponseByIdentifier(String identifier) {
        User user = findByUsernameOrEmail(identifier.trim());
        if (user == null) {
            throw new IllegalArgumentException("User not found: " + identifier);
        }
        return toUserResponse(user);
    }

    public UserResponse getCurrentUser(String username) {
        return toUserResponse(getUserByUsername(username));
    }

    private UserResponse toUserResponse(User user) {
        UserResponse dto = new UserResponse(
                user.getUserId(),
                user.getUsername(),
                user.getEmail(),
                user.getRole().name(),
                user.getCreatedAt()
        );
        dto.setMustChangePassword(Boolean.TRUE.equals(user.getMustChangePassword()));
        return dto;
    }
}
