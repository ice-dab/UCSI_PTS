package org.ucsiUni.core.model;

import java.util.Objects;

/**
 * Represents a single stop along a route.
 */
public class RouteStop {

    private final String name;
    private final int sequence;
    private final int offsetMinutes; // minutes from departure time

    public RouteStop(String name, int sequence, int offsetMinutes) {
        this.name = Objects.requireNonNull(name);
        this.sequence = sequence;
        this.offsetMinutes = offsetMinutes;
    }

    public String getName() {
        return name;
    }

    public int getSequence() {
        return sequence;
    }

    public int getOffsetMinutes() {
        return offsetMinutes;
    }
}