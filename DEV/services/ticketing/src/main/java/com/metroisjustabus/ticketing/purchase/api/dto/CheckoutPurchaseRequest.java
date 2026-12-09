package com.metroisjustabus.ticketing.purchase.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.util.UUID;

public record CheckoutPurchaseRequest(
        @NotNull UUID ticketTypeId,
        @NotNull Mode mode,
        @Valid ExpectedFare expectedFare) {

    public enum Mode { REPLAY, CONFIRM }

    public record ExpectedFare(
            @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal amount,
            @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) { }

    @AssertTrue(message = "Expected fare is required for confirmation and must be omitted for replay")
    public boolean isExpectedFareValidForMode() {
        return mode == Mode.CONFIRM ? expectedFare != null : expectedFare == null;
    }
}
