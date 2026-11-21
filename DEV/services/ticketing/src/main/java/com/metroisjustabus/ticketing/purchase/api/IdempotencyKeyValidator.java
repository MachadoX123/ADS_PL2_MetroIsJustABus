package com.metroisjustabus.ticketing.purchase.api;

import com.metroisjustabus.ticketing.api.TicketingApiException;

/** Reusable HTTP boundary validation; purchase controller must call this in TASK-TKP-11.
 * Preserves the opaque header value exactly (no normalization of idempotency identity).
 */
public final class IdempotencyKeyValidator {
    private IdempotencyKeyValidator() { }

    public static String requireValid(String key) {
        if (key == null || key.isBlank() || key.length() > 255) {
            throw TicketingApiException.validation(
                    "Idempotency-Key must be non-blank and at most 255 characters");
        }
        return key;
    }
}
