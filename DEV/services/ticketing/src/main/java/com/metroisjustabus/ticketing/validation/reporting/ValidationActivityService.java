package com.metroisjustabus.ticketing.validation.reporting;

import com.metroisjustabus.ticketing.api.TicketingApiException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ValidationActivityService {
    private final CoreLineTripsClient core;
    private final ValidationActivityRepository activity;

    public ValidationActivityService(CoreLineTripsClient core, ValidationActivityRepository activity) {
        this.core = core;
        this.activity = activity;
    }

    public ValidationActivityReport report(ValidationActivityQuery query, String authorization, String correlationId) {
        if (!query.to().isAfter(query.from())) {
            throw TicketingApiException.validation("The end of the period must be after its start");
        }
        List<UUID> lineTrips = query.lineId() == null
                ? null : core.tripIds(query.lineId(), authorization, correlationId);
        if (lineTrips != null && (lineTrips.isEmpty()
                || (query.plannedTripId() != null && !lineTrips.contains(query.plannedTripId())))) {
            return new ValidationActivityReport(List.of(), query.page(), query.size(), 0, 0);
        }
        return activity.readPage(query, lineTrips);
    }
}
