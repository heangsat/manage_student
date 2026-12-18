package com.example.management.auth;

import com.example.management.exception.ApiException;
import com.example.management.exception.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private static final Logger logger = LoggerFactory.getLogger(AuthController.class);
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final TokenService tokens;

    public AuthController(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            TokenService tokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.tokens = tokens;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody RegisterRequest request) {
        String username = request.username() == null ? "" : request.username().trim();
        String email = request.email() == null ? null : request.email().trim();
        if (email != null && email.isEmpty()) {
            email = null;
        }
        String password = request.password();

        if (username.isBlank()) {
            throw ApiException.badRequest("Username is required");
        }
        if (username.length() > 80) {
            throw ApiException.badRequest("Username must be 80 characters or fewer");
        }
        if (password == null || password.length() < 8) {
            throw ApiException.badRequest("Password must be at least 8 characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.badRequest("Password must be 72 UTF-8 bytes or fewer");
        }
        if (email != null && email.length() > 254) {
            throw ApiException.badRequest("Email is too long");
        }
        if (users.existsByUsername(username)) {
            throw ApiException.conflict("Username is already taken");
        }
        if (email != null && users.existsByEmail(email)) {
            throw ApiException.conflict("Email is already registered");
        }

        User user = users.save(new User(username, email, passwordEncoder.encode(password), "USER"));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authResponse(user, "Account created successfully"));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        String username = request.username() == null ? "" : request.username().trim();
        String password = request.password();
        if (username.isBlank() || password == null || password.isBlank()) {
            throw ApiException.badRequest("Username and password are required");
        }

        try {
            authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(username, password));
        } catch (AuthenticationException ex) {
            throw ApiException.unauthorized("Invalid username or password");
        }

        User user = users.findByUsername(username).orElseThrow();
        return ResponseEntity.ok(authResponse(user, "Login successful"));
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication authentication) {
        return users.findByUsername(authentication.getName())
                .map(user -> {
                    Map<String, Object> profile = new LinkedHashMap<>();
                    profile.put("id", user.getId());
                    profile.put("username", user.getUsername());
                    profile.put("email", user.getEmail());
                    profile.put("role", user.getRole());
                    return ResponseEntity.ok(profile);
                })
                .orElseThrow(() -> ApiException.unauthorized("The authenticated user was not found"));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            Authentication authentication,
            @RequestHeader("Authorization") String authorization) {
        var claims = tokens.verify(authorization);
        if (claims == null || !claims.getSubject().equals(authentication.getName())) {
            throw ApiException.unauthorized("The bearer token is invalid or does not match the current user");
        }
        tokens.revoke(claims);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApiException(ApiException exception, HttpServletRequest request) {
        return error(exception.getStatus(), exception.getMessage(), request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleInvalidRequestBody(
            HttpMessageNotReadableException exception,
            HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "Request body is missing or contains invalid JSON", request);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ApiError> handleInvalidRequestParameter(Exception exception, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "A request parameter is missing or invalid", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException exception,
            HttpServletRequest request) {
        return error(HttpStatus.METHOD_NOT_ALLOWED, "This HTTP method is not supported for this endpoint", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrityViolation(
            DataIntegrityViolationException exception,
            HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "The request conflicts with existing data", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpectedException(Exception exception, HttpServletRequest request) {
        logger.error("Unexpected error while handling {} {}", request.getMethod(), request.getRequestURI(), exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", request);
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message, HttpServletRequest request) {
        ApiError body = new ApiError(
                Instant.now(), status.value(), status.getReasonPhrase(), message, request.getRequestURI());
        return ResponseEntity.status(status).body(body);
    }

    private AuthResponse authResponse(User user, String message) {
        String token = tokens.issue(user.getUsername(), user.getRole());
        return new AuthResponse(
                token,
                "Bearer",
                tokens.expirationSeconds(),
                user.getUsername(),
                user.getRole(),
                message);
    }

    public record RegisterRequest(String username, String email, String password) {
    }

    public record LoginRequest(String username, String password) {
    }

    public record AuthResponse(
            String token,
            String tokenType,
            long expiresIn,
            String username,
            String role,
            String message) {
    }
}
