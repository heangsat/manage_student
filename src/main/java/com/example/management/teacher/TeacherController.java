package com.example.management.teacher;

import com.example.management.exception.ApiException;
import com.example.management.exception.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
public class TeacherController {
    private static final Logger logger = LoggerFactory.getLogger(TeacherController.class);
    private final TeacherRepository teachers;

    public TeacherController(TeacherRepository teachers) {
        this.teachers = teachers;
    }

    @GetMapping("/teachers")
    public List<Teacher> list() {
        return teachers.findAll();
    }

    @GetMapping({"/teacher/{id}", "/teachers/{id}"})
    public ResponseEntity<Teacher> get(@PathVariable Long id) {
        return teachers.findById(id)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> ApiException.notFound("Teacher with ID " + id + " was not found"));
    }

    @PostMapping({"/teachers", "/teacher"})
    public ResponseEntity<?> create(@RequestBody Teacher teacher) {
        if (teacher.getName() == null || teacher.getName().isBlank()) {
            throw ApiException.badRequest("Teacher name is required");
        }
        teacher.setName(teacher.getName().trim());
        teacher.setPhone(normalizeOptional(teacher.getPhone(), 32, "Phone"));
        teacher.setDepartment(normalizeOptional(teacher.getDepartment(), 100, "Department"));
        teacher.setQualification(normalizeOptional(teacher.getQualification(), 120, "Qualification"));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(teachers.save(teacher));
    }

    @PutMapping({"/teacher/{id}", "/teachers/{id}"})
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody Teacher updated) {
        if (updated.getName() == null || updated.getName().isBlank()) {
            throw ApiException.badRequest("Teacher name is required");
        }
        return teachers.findById(id)
                .<ResponseEntity<?>>map(teacher -> {
                    teacher.setName(updated.getName().trim());
                    teacher.setEmail(updated.getEmail());
                    teacher.setSubject(updated.getSubject());
                    teacher.setPhone(normalizeOptional(updated.getPhone(), 32, "Phone"));
                    teacher.setDepartment(normalizeOptional(updated.getDepartment(), 100, "Department"));
                    teacher.setQualification(normalizeOptional(updated.getQualification(), 120, "Qualification"));
                    return ResponseEntity.ok(teachers.save(teacher));
                })
                .orElseThrow(() -> ApiException.notFound("Teacher with ID " + id + " was not found"));
    }

    @DeleteMapping({"/teacher/{id}", "/teachers/{id}"})
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        if (!teachers.existsById(id)) {
            throw ApiException.notFound("Teacher with ID " + id + " was not found");
        }
        teachers.deleteById(id);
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
