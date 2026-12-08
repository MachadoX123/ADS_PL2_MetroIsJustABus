package com.metroisjustabus.core.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/** Timetable bounds relative to the service date of the first stop. */
public record ScheduledTripTimes(LocalTime departureTime, LocalTime arrivalTime, int arrivalDayOffset) {

    public static Optional<ScheduledTripTimes> fromStopTimes(List<LocalTime> stopTimes) {
        if (stopTimes.isEmpty()) {
            return Optional.empty();
        }
        LocalTime first = stopTimes.getFirst();
        LocalTime previous = first;
        int days = 0;
        for (LocalTime time : stopTimes.subList(1, stopTimes.size())) {
            if (time.isBefore(previous)) {
                days++;
            }
            previous = time;
        }
        return Optional.of(new ScheduledTripTimes(first, previous, days));
    }

    public Interval onDate(LocalDate serviceDate, ZoneId serviceZone) {
        Instant departure = serviceDate.atTime(departureTime).atZone(serviceZone).toInstant();
        Instant arrival = serviceDate.plusDays(arrivalDayOffset).atTime(arrivalTime).atZone(serviceZone).toInstant();
        return new Interval(departure, arrival);
    }

    public record Interval(Instant departure, Instant arrival) {
        public boolean isUsable() {
            return !arrival.isBefore(departure);
        }

        public boolean overlaps(Instant from, Instant through) {
            return isUsable() && !arrival.isBefore(from) && (through == null || !departure.isAfter(through));
        }
    }
}
