package com.metroisjustabus.core.staff.network;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.metroisjustabus.core.domain.Line;
import com.metroisjustabus.core.domain.Stop;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class StaffNetworkDto {

    private static final String NON_BLANK = "(?sU).*\\S.*";

    private StaffNetworkDto() {
    }

    public record CreateLine(
            @NotBlank @Size(max = 255) String name,
            String description,
            Boolean isActive,
            @NotNull List<@NotNull UUID> stopIds
    ) { }

    public record UpdateLine(
            @Size(max = 255) @Pattern(regexp = NON_BLANK) String name,
            String description,
            Boolean isActive
    ) { }

    public record StopOrder(@NotNull List<@NotNull UUID> stopIds) { }

    public record CreateStop(
            @NotBlank @Size(max = 255) String name,
            String description,
            Boolean isActive,
            @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude
    ) { }

    public record UpdateStop(
            @Size(max = 255) @Pattern(regexp = NON_BLANK) String name,
            String description,
            Boolean isActive,
            @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude
    ) { }

    public record LineView(UUID id, String name, String description, boolean isActive) {
        static LineView from(Line line) {
            return new LineView(line.getId(), line.getName(), line.getDescription(), line.isActive());
        }
    }

    public record StopView(UUID id, String name, String description, boolean isActive,
                           double latitude, double longitude) {
        static StopView from(Stop stop) {
            return new StopView(stop.getId(), stop.getName(), stop.getDescription(), stop.isActive(),
                    stop.getLatitude(), stop.getLongitude());
        }
    }

    public record ConflictingTrip(UUID id, UUID scheduleId, String tripNumber) { }

    public record NetworkError(Error error) {
        public record Error(String code, String message,
                            @JsonInclude(JsonInclude.Include.NON_NULL) Details details) { }

        public record Details(List<ConflictingTrip> conflictingTrips) { }
    }
}
