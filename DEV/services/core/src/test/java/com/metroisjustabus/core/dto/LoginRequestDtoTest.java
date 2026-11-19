package com.metroisjustabus.core.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class LoginRequestDtoTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @Test
    @DisplayName("Valid login payload produces zero constraint violations (RF-057, Scenario 1)")
    void validLoginRequest_producesNoViolations() {
        LoginRequestDto dto = new LoginRequestDto("passenger@example.com", "Password123!");
        Set<ConstraintViolation<LoginRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("Email is automatically trimmed and converted to lower case")
    void email_normalizedToLowercaseAndTrimmed() {
        LoginRequestDto dto = new LoginRequestDto("  PASSENGER@Example.Com  ", "Password123!");
        assertThat(dto.email()).isEqualTo("passenger@example.com");
    }

    @Test
    @DisplayName("Invalid email format produces constraint violation (RF-057, Scenario 4)")
    void invalidEmailFormat_producesViolation() {
        LoginRequestDto dto = new LoginRequestDto("not-an-email", "Password123!");
        Set<ConstraintViolation<LoginRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("email"));
    }

    @Test
    @DisplayName("Blank email produces constraint violation (RF-057, Scenario 4)")
    void blankEmail_producesViolation() {
        LoginRequestDto dto = new LoginRequestDto("   ", "Password123!");
        Set<ConstraintViolation<LoginRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("email"));
    }

    @Test
    @DisplayName("Blank password produces constraint violation (RF-057, Scenario 4)")
    void blankPassword_producesViolation() {
        LoginRequestDto dto = new LoginRequestDto("passenger@example.com", "   ");
        Set<ConstraintViolation<LoginRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("password"));
    }

    @Test
    @DisplayName("Password exceeding 128 characters produces constraint violation (RF-057, Anti-DoS)")
    void passwordExceeding128Chars_producesViolation() {
        String longPassword = "a".repeat(129);
        LoginRequestDto dto = new LoginRequestDto("passenger@example.com", longPassword);
        Set<ConstraintViolation<LoginRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("password")
                && v.getMessage().contains("128"));
    }
}
