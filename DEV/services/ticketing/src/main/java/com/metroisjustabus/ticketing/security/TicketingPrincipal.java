package com.metroisjustabus.ticketing.security;

import java.util.UUID;

/** Verified identity provided by Core, never by a client-supplied passengerId. */
public record TicketingPrincipal(UUID userId, String role) { }
