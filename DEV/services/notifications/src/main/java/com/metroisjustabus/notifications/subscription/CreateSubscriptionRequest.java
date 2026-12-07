package com.metroisjustabus.notifications.subscription;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public record CreateSubscriptionRequest(
    @NotNull TargetType targetType,
    @NotNull UUID targetId,
    LocalDate occurrenceDate
) { }
