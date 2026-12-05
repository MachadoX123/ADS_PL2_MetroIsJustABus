package com.metroisjustabus.core.dto;

import com.metroisjustabus.core.domain.DayOfWeek;
import com.metroisjustabus.core.domain.OperationalCondition;
import jakarta.validation.constraints.Size;

/**
 * Request body for staff schedule updates (RF-043 emission point).
 * All fields are optional; only provided fields are applied.
 */
public record UpdateScheduleRequestDto(
    @Size(max = 255) String name,
    DayOfWeek dayOfWeek,
    OperationalCondition operationalCondition,
    Boolean isActive
) { }
