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

class RegisterRequestDtoTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @Test
    @DisplayName("Valid registration payload produces zero constraint violations (REQ-ACC-01)")
    void validRequest_producesNoViolations() {
        RegisterRequestDto dto = new RegisterRequestDto("carlos.mendes@example.com", "Password123", "Carlos Mendes");
        Set<ConstraintViolation<RegisterRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("Invalid email format produces constraint violation (REQ-ACC-03, Scenario 4)")
    void invalidEmailFormat_producesViolation() {
        RegisterRequestDto dto = new RegisterRequestDto("invalid-email-format", "Password123", "Carlos Mendes");
        Set<ConstraintViolation<RegisterRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("email"));
    }

    @Test
    @DisplayName("Blank email produces constraint violation (REQ-ACC-03)")
    void blankEmail_producesViolation() {
        RegisterRequestDto dto = new RegisterRequestDto("   ", "Password123", "Carlos Mendes");
        Set<ConstraintViolation<RegisterRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("email"));
    }

    @Test
    @DisplayName("Password with fewer than 8 characters produces constraint violation (REQ-ACC-04, Scenario 3)")
    void shortPassword_producesViolation() {
        RegisterRequestDto dto = new RegisterRequestDto("carlos.mendes@example.com", "short", "Carlos Mendes");
        Set<ConstraintViolation<RegisterRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("password"));
    }

    @Test
    @DisplayName("Password exceeding 128 characters produces constraint violation (DoS protection, REQ-ACC-04)")
    void longPassword_producesViolation() {
        String longPassword = "P".repeat(129);
        RegisterRequestDto dto = new RegisterRequestDto("carlos.mendes@example.com", longPassword, "Carlos Mendes");
        Set<ConstraintViolation<RegisterRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("password"));
    }

    @Test
    @DisplayName("Blank password produces constraint violation (REQ-ACC-04)")
    void blankPassword_producesViolation() {
        RegisterRequestDto dto = new RegisterRequestDto("carlos.mendes@example.com", "   ", "Carlos Mendes");
        Set<ConstraintViolation<RegisterRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("password"));
    }

    @Test
    @DisplayName("Name exceeding 100 characters produces constraint violation (REQ-ACC-01 / design.md)")
    void longName_producesViolation() {
        String longName = "A".repeat(101);
        RegisterRequestDto dto = new RegisterRequestDto("carlos.mendes@example.com", "Password123", longName);
        Set<ConstraintViolation<RegisterRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("name"));
    }

    @Test
    @DisplayName("Null name is permitted (optional field)")
    void nullName_isPermitted() {
        RegisterRequestDto dto = new RegisterRequestDto("carlos.mendes@example.com", "Password123", null);
        Set<ConstraintViolation<RegisterRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("Email is normalized with trim and lowercase before validation (REQ-ACC-09)")
    void email_isNormalizedBeforeValidation() {
        RegisterRequestDto dto = new RegisterRequestDto("   CARLOS.MENDES@Example.com   ", "Password123", "  Carlos Mendes  ");
        assertThat(dto.email()).isEqualTo("carlos.mendes@example.com");
        assertThat(dto.name()).isEqualTo("Carlos Mendes");
        Set<ConstraintViolation<RegisterRequestDto>> violations = validator.validate(dto);
        assertThat(violations).isEmpty();
    }
}
