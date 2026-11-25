package com.metroisjustabus.ticketing.purchase.api.dto;

import java.util.UUID;

/** Provisional successful purchase representation (DEC-TKP-03).
 * The status/retry/pending semantics are NOT settled here (DEC-TKP-04).
 */
public record PurchaseResponse(
        UUID purchaseId,
        String purchaseStatus,
        UUID ticketId,
        String ticketState,
        String amount,
        String currency) { }
