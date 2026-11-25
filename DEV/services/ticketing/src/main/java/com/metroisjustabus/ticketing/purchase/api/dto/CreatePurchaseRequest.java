package com.metroisjustabus.ticketing.purchase.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Purchase only identifies a ticket type; buyer identity comes from the verified principal. */
public record CreatePurchaseRequest(
        @NotNull(message = "ticketTypeId is required") UUID ticketTypeId) { }
