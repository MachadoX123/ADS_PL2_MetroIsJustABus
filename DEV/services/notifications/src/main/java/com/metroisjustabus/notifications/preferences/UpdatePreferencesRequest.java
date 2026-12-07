package com.metroisjustabus.notifications.preferences;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record UpdatePreferencesRequest(
    @NotNull List<String> channels,
    @NotNull List<String> eventTypes
) { }
