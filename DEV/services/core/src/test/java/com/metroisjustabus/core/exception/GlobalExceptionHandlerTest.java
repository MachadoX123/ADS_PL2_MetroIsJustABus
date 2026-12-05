package com.metroisjustabus.core.exception;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import com.metroisjustabus.core.dto.ApiErrorResponse;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler exceptionHandler;

    @BeforeEach
    void setUp() {
        exceptionHandler = new GlobalExceptionHandler();
    }

    @Test
    @DisplayName("EmailAlreadyExistsException returns HTTP 409 with EMAIL_ALREADY_EXISTS (Scenario 2)")
    void handleEmailAlreadyExistsException_returns409() {
        EmailAlreadyExistsException ex = new EmailAlreadyExistsException("Unable to register with this email. If you already have an account, please try signing in.");

        ResponseEntity<ApiErrorResponse> response = exceptionHandler.handleEmailAlreadyExistsException(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error().code()).isEqualTo("EMAIL_ALREADY_EXISTS");
        assertThat(response.getBody().error().message()).isEqualTo("Unable to register with this email. If you already have an account, please try signing in.");
    }

    @Test
    @DisplayName("DataIntegrityViolationException returns HTTP 409 with EMAIL_ALREADY_EXISTS (Scenario 2 concurrency)")
    void handleDataIntegrityViolation_returns409() {
        DataIntegrityViolationException ex = new DataIntegrityViolationException("duplicate key value violates unique constraint \"idx_users_email_unique\"");

        ResponseEntity<ApiErrorResponse> response = exceptionHandler.handleDataIntegrityViolation(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error().code()).isEqualTo("EMAIL_ALREADY_EXISTS");
        assertThat(response.getBody().error().message()).isEqualTo("Unable to register with this email. If you already have an account, please try signing in.");
    }

    @Test
    @DisplayName("MethodArgumentNotValidException returns HTTP 400 with VALIDATION_ERROR (Scenario 3 & 4)")
    void handleValidationException_returns400() throws NoSuchMethodException {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "target");
        bindingResult.addError(new FieldError("target", "password", "Password must be at least 8 characters long"));

        MethodParameter parameter = new MethodParameter(
            this.getClass().getDeclaredMethod("setUp"), -1
        );
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(parameter, bindingResult);

        ResponseEntity<ApiErrorResponse> response = exceptionHandler.handleValidationException(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error().code()).isEqualTo("VALIDATION_ERROR");
        assertThat(response.getBody().error().message()).isEqualTo("Password must be at least 8 characters long");
    }

    @Test
    @DisplayName("InvalidCredentialsException returns HTTP 401 with INVALID_CREDENTIALS (RF-057, Scenarios 2 & 3)")
    void handleInvalidCredentialsException_returns401() {
        InvalidCredentialsException ex = new InvalidCredentialsException("Invalid email or password");

        ResponseEntity<ApiErrorResponse> response = exceptionHandler.handleInvalidCredentialsException(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error().code()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(response.getBody().error().message()).isEqualTo("Invalid email or password");
    }
}

