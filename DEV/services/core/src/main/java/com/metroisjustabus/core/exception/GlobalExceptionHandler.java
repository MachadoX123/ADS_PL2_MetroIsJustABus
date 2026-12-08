package com.metroisjustabus.core.exception;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.metroisjustabus.core.dto.ApiErrorResponse;

/**
 * Controller advice mapping application exceptions into the standardized API error envelope.
 * Strictly adheres to conventions.md and TASK-ACC-04.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidationException(MethodArgumentNotValidException ex) {
        FieldError fieldError = ex.getBindingResult().getFieldError();
        String message = fieldError != null ? fieldError.getDefaultMessage() : "Validation error";
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails("VALIDATION_ERROR", message)
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<ApiErrorResponse> handleEmailAlreadyExistsException(EmailAlreadyExistsException ex) {
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails("EMAIL_ALREADY_EXISTS", ex.getMessage())
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase() : "";
        String code;
        String message;
        if (msg.contains("email") || msg.contains("idx_users_email")) {
            code = "EMAIL_ALREADY_EXISTS";
            message = "Unable to register with this email. If you already have an account, please try signing in.";
        } else {
            code = "CONFLICT";
            message = "The request could not be completed due to a conflict.";
        }
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails(code, message)
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidCredentialsException(InvalidCredentialsException ex) {
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails("INVALID_CREDENTIALS", ex.getMessage())
        );
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleResourceNotFound(ResourceNotFoundException ex) {
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails(ex.getErrorCode(), ex.getMessage())
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    @ExceptionHandler(DisruptionAlreadyResolvedException.class)
    public ResponseEntity<ApiErrorResponse> handleDisruptionAlreadyResolved(DisruptionAlreadyResolvedException ex) {
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails("DISRUPTION_ALREADY_RESOLVED", ex.getMessage())
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails("VALIDATION_ERROR", ex.getMessage())
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleNotReadable(
            org.springframework.http.converter.HttpMessageNotReadableException ex) {
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails("VALIDATION_ERROR", "Malformed or invalid request payload")
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException ex) {
        String message = ex.getName() != null
                ? "Invalid value for parameter '" + ex.getName() + "'"
                : "Invalid query or path parameter";
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails("VALIDATION_ERROR", message)
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(org.springframework.security.access.AccessDeniedException ex) {
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails("FORBIDDEN", "You do not have permission to perform this action")
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    @ExceptionHandler(org.springframework.dao.DataAccessException.class)
    public ResponseEntity<ApiErrorResponse> handleDataAccessException(org.springframework.dao.DataAccessException ex) {
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails("INTERNAL_ERROR", "An unexpected error occurred. Please try again later.")
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGenericException(Exception ex) {
        ApiErrorResponse response = new ApiErrorResponse(
            new ApiErrorResponse.ErrorDetails("INTERNAL_ERROR", "An unexpected error occurred. Please try again later.")
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
