package com.metroisjustabus.core.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.AssertTrue;

public record UpdatePlannedTripCapacityRequest(JsonNode capacity) {

    @JsonIgnore
    @AssertTrue(message = "Capacity must be an integer between 1 and 2147483647")
    public boolean isCapacityValid() {
        return capacity != null && capacity.isIntegralNumber() && capacity.canConvertToInt()
                && capacity.intValue() > 0;
    }
}
