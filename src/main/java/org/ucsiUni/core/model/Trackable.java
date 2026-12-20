package org.ucsiUni.core.model;

/**
 * Marker interface for things that have a location and status that can be tracked.
 */
public interface Trackable {

    String getLocation();

    String getStatus();
}
