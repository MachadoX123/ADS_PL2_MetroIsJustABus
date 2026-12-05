package com.metroisjustabus.core.domain;

/**
 * Enum representing the scope of a disruption (RF-008).
 * LINE: affects a complete line. STOPS: affects individual stops.
 * TRIPS: affects particular planned trips. PERIOD: affects a time range.
 */
public enum DisruptionScope {
    LINE,
    STOPS,
    TRIPS,
    PERIOD
}
