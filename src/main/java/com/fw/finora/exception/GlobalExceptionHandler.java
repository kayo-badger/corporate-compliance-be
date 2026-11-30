package com.fw.finora.exception;

import com.fw.finora.helper.constant.ResponseStatus;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.validation.FieldError;

import java.util.LinkedHashMap;

import jakarta.validation.ConstraintViolation;

import org.springframework.web.HttpRequestMethodNotSupportedException;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {


    private ResponseEntity<ApiResponse<Object>> build(HttpStatus status, ApiError error) {
        return ResponseEntity.status(status).body(ApiResponse.fail(error));
    }

    private ResponseEntity<ApiResponse<Object>> build(HttpStatus status, ResponseStatus code, String message) {
        return build(status, ApiError.of(code, message));
    }

    /* ============ validation ============ */
    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ApiResponse<Object>> handleValidation(ValidationException ex) {
        log.warn("Validation failed: {}", ex.getFields());
        return build(HttpStatus.BAD_REQUEST, new ApiError(ResponseStatus.BAD_REQUEST, ex.getMessage(), ex.getFields()));
    }

    // @Valid @RequestBody -> @NotNull, @NotBlank, @Email, @Size ...
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Object>> handleBodyValidation(MethodArgumentNotValidException ex) {
        Map<String, List<String>> fields = ex.getBindingResult().getFieldErrors().stream().collect(Collectors.groupingBy(FieldError::getField, LinkedHashMap::new, Collectors.mapping(e -> Objects.requireNonNullElse(e.getDefaultMessage(), "is invalid"), Collectors.toList())));

        log.warn("Body validation failed: {}", fields);
        return build(HttpStatus.BAD_REQUEST, new ApiError(ResponseStatus.BAD_REQUEST, "Some fields need attention", fields));
    }

    // @Validated on params / path variables / service methods
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Object>> handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, List<String>> fields = ex.getConstraintViolations().stream().collect(Collectors.groupingBy(v -> {
            String path = v.getPropertyPath().toString();
            return path.substring(path.lastIndexOf('.') + 1);
        }, LinkedHashMap::new, Collectors.mapping(ConstraintViolation::getMessage, Collectors.toList())));

        log.warn("Constraint violation: {}", fields);
        return build(HttpStatus.BAD_REQUEST, new ApiError(ResponseStatus.BAD_REQUEST, "Some fields need attention", fields));
    }


    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Object>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        log.warn("Type mismatch on '{}': {}", ex.getName(), ex.getValue());
        Map<String, List<String>> fields = Map.of(ex.getName(), List.of("has an invalid value"));
        return build(HttpStatus.BAD_REQUEST, new ApiError(ResponseStatus.BAD_REQUEST, "Some fields need attention", fields));
    }


    @ExceptionHandler(CustomNotFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleNotFound(CustomNotFoundException ex) {
        log.warn("Not found: {}", ex.getMessage());
        return build(HttpStatus.NOT_FOUND, ResponseStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(CustomApiException.class)
    public ResponseEntity<ApiResponse<Object>> handleCustomApi(CustomApiException ex) {
        log.warn("API exception: {}", ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, ResponseStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiResponse<Object>> handleConflict(ConflictException ex) {
        log.warn("Conflict: {}", ex.getMessage());
        return build(HttpStatus.CONFLICT, ResponseStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ApiResponse<Object>> handleUnauthorized(UnauthorizedException ex) {
        log.warn("Unauthorized: {}", ex.getMessage());
        return build(HttpStatus.UNAUTHORIZED, ResponseStatus.UNAUTHORIZED, ex.getMessage());
    }

    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<ApiResponse<Object>> handleForbidden(ForbiddenException ex) {
        log.warn("Forbidden: {}", ex.getMessage());
        return build(HttpStatus.FORBIDDEN, ResponseStatus.ACCESS_DENIED, ex.getMessage());
    }

    /* ============ spring security ============ */

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Object>> handleSpringAccessDenied(org.springframework.security.access.AccessDeniedException ex) {
        return build(HttpStatus.FORBIDDEN, ResponseStatus.ACCESS_DENIED, "You do not have permission to perform this action");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Object>> handleAccessDenied(AccessDeniedException ex) {
        log.warn("Access denied: {}", ex.getMessage());
        return build(HttpStatus.FORBIDDEN, ResponseStatus.ACCESS_DENIED, "You do not have permission to perform this action");
    }

    /* ============ routing ============ */

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Object>> handleNoResource(NoResourceFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ResponseStatus.NOT_FOUND, "Resource not found");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Object>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, ResponseStatus.METHOD_NOT_ALLOWED, "This method is not supported on this endpoint");
    }

    /* ============ catch-all ============ */

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Object>> handleUnexpected(Exception ex) {
        log.error("Internal Server Error", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ResponseStatus.INTERNAL_SERVER_ERROR, "Something went wrong, please contact administrator.");
    }
}
