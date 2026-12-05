package com.metroisjustabus.core.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public final class TripStopOrder {

    private TripStopOrder() {
    }

    public static boolean matches(List<UUID> route, List<UUID> visits, Direction direction, boolean legacyInbound) {
        var servedStops = new HashSet<>(visits);
        List<UUID> ordered = route.stream().filter(servedStops::contains).toList();
        if (ordered.size() != visits.size()) {
            return false;
        }
        return switch (direction) {
            case OUTBOUND -> ordered.equals(visits);
            case INBOUND -> ordered.reversed().equals(visits) || (legacyInbound && ordered.equals(visits));
            case CIRCULAR -> isRotation(ordered, visits) || isRotation(ordered.reversed(), visits);
        };
    }

    private static boolean isRotation(List<UUID> route, List<UUID> visits) {
        List<UUID> loop = new ArrayList<>(route);
        loop.addAll(route);
        return Collections.indexOfSubList(loop, visits) >= 0;
    }
}
