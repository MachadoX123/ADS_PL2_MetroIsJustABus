package com.metroisjustabus.ticketing.purchase;

import java.math.BigDecimal;

/** Fare explicitly accepted by the passenger for creation of a purchase. */
public record PurchaseFare(BigDecimal amount, String currency) {
    boolean matches(BigDecimal currentAmount, String currentCurrency) {
        return amount.compareTo(currentAmount) == 0 && currency.equals(currentCurrency);
    }
}
