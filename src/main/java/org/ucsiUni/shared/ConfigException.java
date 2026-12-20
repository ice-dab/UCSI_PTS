package org.ucsiUni.shared;

/** Configuration problem (missing/invalid DB settings). Message is shown to user as-is. */
public class ConfigException extends AppException {

    public ConfigException(String message) {
        super(message);
    }
}
