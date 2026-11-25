package com.metroisjustabus.ticketing.purchase;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/**
 * Stable fingerprint of the currently supported purchase request body.
 * The only client-controlled field in CreatePurchaseRequest is ticketTypeId.
 * Amount/currency are server-side snapshots and must not change replay identity.
 */
public final class PurchaseRequestFingerprint {
    private PurchaseRequestFingerprint() { }

    public static String forTicketType(UUID ticketTypeId) {
        Objects.requireNonNull(ticketTypeId, "ticketTypeId is required");
        String canonical = "ticketTypeId=" + ticketTypeId;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }
}
