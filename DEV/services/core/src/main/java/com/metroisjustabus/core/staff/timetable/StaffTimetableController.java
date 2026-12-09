package com.metroisjustabus.core.staff.timetable;

import com.metroisjustabus.core.dto.ApiErrorResponse;
import com.metroisjustabus.core.dto.ApiErrorResponse.ErrorDetails;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.CreateSchedule;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.CreateTrip;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.ScheduleView;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.TripReference;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.TripView;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.UpdateSchedule;
import com.metroisjustabus.core.staff.timetable.StaffTimetableDto.UpdateTrip;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
@RequestMapping("/api/v1/staff/lines/{lineId}")
@PreAuthorize("hasRole('STAFF')")
public class StaffTimetableController {

    private final StaffTimetableService timetable;

    public StaffTimetableController(StaffTimetableService timetable) {
        this.timetable = timetable;
    }

    @GetMapping("/schedules")
    public List<ScheduleView> listSchedules(@PathVariable UUID lineId) {
        return timetable.listSchedules(lineId);
    }

    @GetMapping("/planned-trips")
    public List<TripReference> listLineTrips(@PathVariable UUID lineId) {
        return timetable.listLineTrips(lineId);
    }

    @PostMapping("/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    public ScheduleView createSchedule(@PathVariable UUID lineId, @Valid @RequestBody CreateSchedule request) {
        return timetable.createSchedule(lineId, request);
    }

    @PatchMapping("/schedules/{scheduleId}")
    public ScheduleView updateSchedule(@PathVariable UUID lineId, @PathVariable UUID scheduleId,
                                       @Valid @RequestBody UpdateSchedule request) {
        return timetable.updateSchedule(lineId, scheduleId, request);
    }

    @GetMapping("/schedules/{scheduleId}/planned-trips")
    public List<TripView> listTrips(@PathVariable UUID lineId, @PathVariable UUID scheduleId) {
        return timetable.listTrips(lineId, scheduleId);
    }

    @PostMapping("/schedules/{scheduleId}/planned-trips")
    @ResponseStatus(HttpStatus.CREATED)
    public TripView createTrip(@PathVariable UUID lineId, @PathVariable UUID scheduleId,
                               @Valid @RequestBody CreateTrip request) {
        return timetable.createTrip(lineId, scheduleId, request);
    }

    @PatchMapping("/schedules/{scheduleId}/planned-trips/{plannedTripId}")
    public TripView updateTrip(@PathVariable UUID lineId, @PathVariable UUID scheduleId,
                               @PathVariable UUID plannedTripId, @Valid @RequestBody UpdateTrip request) {
        return timetable.updateTrip(lineId, scheduleId, plannedTripId, request);
    }

    @ExceptionHandler(StaffTimetableService.InvalidStopTimesException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public ApiErrorResponse invalidStopTimes(StaffTimetableService.InvalidStopTimesException error) {
        return new ApiErrorResponse(new ErrorDetails("INVALID_STOP_SEQUENCE", error.getMessage()));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiErrorResponse duplicateTripNumber() {
        return new ApiErrorResponse(new ErrorDetails("TRIP_NUMBER_CONFLICT",
                "A trip with this number already exists in this schedule."));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse invalidRequest() {
        return new ApiErrorResponse(new ErrorDetails("VALIDATION_ERROR", "Check the identifier and request fields."));
    }
}
