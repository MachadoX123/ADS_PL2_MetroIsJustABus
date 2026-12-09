package com.metroisjustabus.core.domain;

/**
 * Lifecycle event captured in an immutable disruption history revision (RF-055).
 */
public enum DisruptionHistoryEventType {
    CREATED,
    UPDATED,
    RESOLVED,
    BASELINE
}
