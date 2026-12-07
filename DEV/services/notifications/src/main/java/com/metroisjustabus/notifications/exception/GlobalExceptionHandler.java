package com.metroisjustabus.notifications.exception;

import com.metroisjustabus.notifications.dto.ApiErrorResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Standardized error envelope for all Notifications service endpoints.
 * HTTP codes: 400, 401, 403, 404, 409, 422.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        FieldError fe = ex.getBindingResult().getFieldError();
        String message = fe != null ? fe.getDefaultMessage() : "Validation error";
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ApiErrorResponse(new ApiErrorResponse.ErrorDetails("VALIDATION_ERROR", message)));
    }

    @ExceptionHandler(SubscriptionAlreadyExistsException.class)
    public ResponseEntity<ApiErrorResponse> handleSubscriptionExists(SubscriptionAlreadyExistsException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ApiErrorResponse(new ApiErrorResponse.ErrorDetails("SUBSCRIPTION_ALREADY_EXISTS", ex.getMessage())));
    }

    @ExceptionHandler(InvalidTargetException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidTarget(InvalidTargetException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body(new ApiErrorResponse(new ApiErrorResponse.ErrorDetails("INVALID_TARGET", ex.getMessage())));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ApiErrorResponse(new ApiErrorResponse.ErrorDetails(ex.getErrorCode(), ex.getMessage())));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
        String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase() : "";
        if (msg.contains("idx_subscriptions_unique")) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiErrorResponse(
                    new ApiErrorResponse.ErrorDetails("SUBSCRIPTION_ALREADY_EXISTS",
                        "You are already subscribed to this target.")));
        }
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ApiErrorResponse(
                new ApiErrorResponse.ErrorDetails("CONFLICT", "The request could not be completed due to a conflict.")));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ApiErrorResponse(new ApiErrorResponse.ErrorDetails("VALIDATION_ERROR", ex.getMessage())));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(new ApiErrorResponse(new ApiErrorResponse.ErrorDetails("FORBIDDEN", "Passenger role required.")));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(new ApiErrorResponse(
                new ApiErrorResponse.ErrorDetails("INTERNAL_ERROR", "An unexpected error occurred.")));
    }
}
