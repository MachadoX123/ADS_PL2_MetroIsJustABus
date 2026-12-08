package com.metroisjustabus.core.staff.timetable;

import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.Direction;
import com.metroisjustabus.core.domain.OperationalCondition;
import com.metroisjustabus.core.domain.PlannedTrip;
import com.metroisjustabus.core.domain.Schedule;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public final class StaffTimetableDto {

    private static final String NON_BLANK = "(?sU).*\\S.*";

    private StaffTimetableDto() {
    }

    public record CreateSchedule(
            @NotBlank @Size(max = 255) String name,
            @NotNull DayOfWeek dayOfWeek,
            @NotNull OperationalCondition operationalCondition,
            Boolean isActive
    ) { }

    public record UpdateSchedule(
            @Size(max = 255) @Pattern(regexp = NON_BLANK) String name,
            DayOfWeek dayOfWeek,
            OperationalCondition operationalCondition,
            Boolean isActive
    ) { }

    public record StopTime(@NotNull UUID stopId, @NotNull LocalTime expectedTime) {
        public StopTime {
            if (expectedTime != null) {
                expectedTime = expectedTime.withNano(0);
            }
        }
    }

    public record CreateTrip(
            @NotBlank @Size(max = 50) String tripNumber,
            @NotNull Direction direction,
            @NotNull @Positive Integer capacity,
            Boolean isActive,
            @NotEmpty List<@NotNull @Valid StopTime> stopTimes
    ) { }

    public record UpdateTrip(
            @Size(max = 50) @Pattern(regexp = NON_BLANK) String tripNumber,
            Direction direction,
            Boolean isActive,
            @Size(min = 1) List<@NotNull @Valid StopTime> stopTimes
    ) { }

    public record ScheduleView(UUID id, UUID lineId, String name, DayOfWeek dayOfWeek,
                               OperationalCondition operationalCondition, boolean isActive) {
        static ScheduleView from(Schedule schedule) {
            return new ScheduleView(schedule.getId(), schedule.getLine().getId(), schedule.getName(),
                    schedule.getDayOfWeek(), schedule.getOperationalCondition(), schedule.isActive());
        }
    }

    public record TripView(UUID id, UUID scheduleId, String tripNumber, Direction direction, int capacity,
                           boolean isActive, List<StopTime> stopTimes) {
        static TripView from(PlannedTrip trip) {
            List<StopTime> times = trip.getDailyOccurrences().stream()
                    .map(visit -> new StopTime(visit.getStop().getId(), visit.getExpectedTime().toLocalTime()))
                    .toList();
            return new TripView(trip.getId(), trip.getSchedule().getId(), trip.getTripNumber(),
                    trip.getDirection(), trip.getCapacity(), trip.isActive(), times);
        }
    }

    public record TripReference(UUID id, String label, boolean isActive) {
        static TripReference from(PlannedTrip trip) {
            Schedule schedule = trip.getSchedule();
            String label = "%s — Trip %s (%s)".formatted(schedule.getName(), trip.getTripNumber(), trip.getDirection());
            return new TripReference(trip.getId(), label,
                    schedule.getLine().isActive() && schedule.isActive() && trip.isActive());
        }
    }
}
