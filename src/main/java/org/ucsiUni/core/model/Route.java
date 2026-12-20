package org.ucsiUni.core.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Represents a route in the transportation system.
 */
public class Route {

    private final String routeId;
    private final String routeName;
    private final String startPoint;
    private final String endPoint;
    private final List<RouteStop> stops;
    private final BigDecimal distanceKm;
    private final BigDecimal baseFare;

    public Route(String routeId, String routeName, String startPoint, String endPoint,
                 List<RouteStop> stops, BigDecimal distanceKm, BigDecimal baseFare) {
        this.routeId = Objects.requireNonNull(routeId);
        this.routeName = Objects.requireNonNull(routeName);
        this.startPoint = Objects.requireNonNull(startPoint);
        this.endPoint = Objects.requireNonNull(endPoint);
        this.stops = new ArrayList<>(Objects.requireNonNull(stops));
        this.distanceKm = Objects.requireNonNull(distanceKm);
        this.baseFare = Objects.requireNonNull(baseFare);
    }

    public void addStop(RouteStop stop) {
        this.stops.add(Objects.requireNonNull(stop));
    }

    public String getRouteId() {
        return routeId;
    }

    public String getRouteName() {
        return routeName;
    }

    public String getStartPoint() {
        return startPoint;
    }

    public String getEndPoint() {
        return endPoint;
    }

    public List<RouteStop> getStops() {
        return Collections.unmodifiableList(stops);
    }

    public BigDecimal getDistanceKm() {
        return distanceKm;
    }

    public BigDecimal getBaseFare() {
        return baseFare;
    }
}