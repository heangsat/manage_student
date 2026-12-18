package com.example.management.student;

import com.example.management.exception.ApiException;
import com.example.management.exception.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api")
public class StudentController {
    private static final Logger logger = LoggerFactory.getLogger(StudentController.class);
    private final StudentRepository students;

    public StudentController(StudentRepository students) {
        this.students = students;
    }

    @GetMapping("/students")
    public List<StudentResponse> list() {
        return students.findAll().stream().map(this::toResponse).toList();
    }

    @GetMapping({"/student/{id}", "/students/{id}"})
    public ResponseEntity<StudentResponse> get(@PathVariable Long id) {
        return students.findById(id)
                .map(student -> ResponseEntity.ok(toResponse(student)))
                .orElseThrow(() -> ApiException.notFound("Student with ID " + id + " was not found"));
    }

    @PostMapping({"/students", "/student"})
    public ResponseEntity<?> create(@RequestBody Student student) {
        if (student.getName() == null || student.getName().isBlank()) {
            throw ApiException.badRequest("Student name is required");
        }
        student.setName(student.getName().trim());
        student.setPhone(normalizeOptional(student.getPhone(), 32, "Phone"));
        student.setGrade(normalizeOptional(student.getGrade(), 80, "Grade/class"));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(toResponse(students.save(student)));
    }

    @PutMapping({"/student/{id}", "/students/{id}"})
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Student updated) {
        if (updated.getName() == null || updated.getName().isBlank()) {
            throw ApiException.badRequest("Student name is required");
        }
        return students.findById(id)
                .<ResponseEntity<?>>map(student -> {
                    student.setName(updated.getName().trim());
                    student.setEmail(updated.getEmail());
                    student.setPhone(normalizeOptional(updated.getPhone(), 32, "Phone"));
                    student.setGrade(normalizeOptional(updated.getGrade(), 80, "Grade/class"));
                    student.setDateOfBirth(updated.getDateOfBirth());
                    return ResponseEntity.ok(toResponse(students.save(student)));
                })
                .orElseThrow(() -> ApiException.notFound("Student with ID " + id + " was not found"));
    }

    @DeleteMapping({"/student/{id}", "/students/{id}"})
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        if (!students.existsById(id)) {
            throw ApiException.notFound("Student with ID " + id + " was not found");
        }
        students.deleteById(id);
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

    private StudentResponse toResponse(Student student) {
        boolean admin = currentUserIsAdmin();
        return new StudentResponse(
                student.getId(),
                student.getName(),
                student.getEmail(),
                admin ? student.getPhone() : null,
                student.getGrade(),
                admin ? student.getDateOfBirth() : null);
    }

    private boolean currentUserIsAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                        .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    private record StudentResponse(
            Long id,
            String name,
            String email,
            String phone,
            String grade,
            java.time.LocalDate dateOfBirth) {
    }

    private String normalizeOptional(String value, int maxLength, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.length() > maxLength) {
            throw ApiException.badRequest(label + " must be " + maxLength + " characters or fewer");
        }
        return normalized;
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message, HttpServletRequest request) {
        ApiError body = new ApiError(
                Instant.now(), status.value(), status.getReasonPhrase(), message, request.getRequestURI());
        return ResponseEntity.status(status).body(body);
    }
}
