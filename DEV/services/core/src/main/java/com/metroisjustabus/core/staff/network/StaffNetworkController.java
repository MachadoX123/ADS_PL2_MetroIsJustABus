package com.metroisjustabus.core.staff.network;

import com.metroisjustabus.core.dto.ApiErrorResponse;
import com.metroisjustabus.core.dto.LineStopDto;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.CreateLine;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.CreateStop;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.LineView;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.NetworkError;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.StopOrder;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.StopView;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.UpdateLine;
import com.metroisjustabus.core.staff.network.StaffNetworkDto.UpdateStop;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
@RequestMapping("/api/v1/staff")
@PreAuthorize("hasRole('STAFF')")
public class StaffNetworkController {

    private final StaffNetworkService network;

    public StaffNetworkController(StaffNetworkService network) {
        this.network = network;
    }

    @GetMapping("/lines")
    public List<LineView> listLines() {
        return network.listLines();
    }

    @PostMapping("/lines")
    @ResponseStatus(HttpStatus.CREATED)
    public LineView createLine(@Valid @RequestBody CreateLine request) {
        return network.createLine(request);
    }

    @PatchMapping("/lines/{lineId}")
    public LineView updateLine(@PathVariable UUID lineId, @Valid @RequestBody UpdateLine request) {
        return network.updateLine(lineId, request);
    }

    @GetMapping("/lines/{lineId}/stops")
    public List<LineStopDto> listLineStops(@PathVariable UUID lineId) {
        return network.listLineStops(lineId);
    }

    @PutMapping("/lines/{lineId}/stops")
    public List<LineStopDto> replaceLineStops(@PathVariable UUID lineId, @Valid @RequestBody StopOrder request) {
        return network.replaceLineStops(lineId, request.stopIds());
    }

    @GetMapping("/stops")
    public List<StopView> listStops() {
        return network.listStops();
    }

    @PostMapping("/stops")
    @ResponseStatus(HttpStatus.CREATED)
    public StopView createStop(@Valid @RequestBody CreateStop request) {
        return network.createStop(request);
    }

    @PatchMapping("/stops/{stopId}")
    public StopView updateStop(@PathVariable UUID stopId, @Valid @RequestBody UpdateStop request) {
        return network.updateStop(stopId, request);
    }

    @ExceptionHandler(StaffNetworkException.class)
    public ResponseEntity<NetworkError> handleNetworkRule(StaffNetworkException exception) {
        NetworkError.Details details = exception.conflictingTrips().isEmpty()
                ? null : new NetworkError.Details(exception.conflictingTrips());
        var error = new NetworkError.Error(exception.code(), exception.getMessage(), details);
        return ResponseEntity.status(exception.status()).body(new NetworkError(error));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiErrorResponse handleInvalidRequest() {
        return new ApiErrorResponse(new ApiErrorResponse.ErrorDetails(
                "VALIDATION_ERROR", "Check the resource identifier and request fields."));
    }
}
