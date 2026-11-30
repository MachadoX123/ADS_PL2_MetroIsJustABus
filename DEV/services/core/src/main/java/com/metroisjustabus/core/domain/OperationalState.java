package com.metroisjustabus.core.domain;

/**
 * Enum representing the computed operational state of a resource
 * based on active disruptions (RF-011, RF-013).
 * Precedence: CANCELLED > DIVERTED > DELAYED > NORMAL.
 */
public enum OperationalState {
    NORMAL,
    DELAYED,
    DIVERTED,
    CANCELLED
}
