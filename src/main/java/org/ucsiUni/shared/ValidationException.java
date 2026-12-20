package org.ucsiUni.shared;

/** User input failed validation. Message is human-readable and safe to display. */
public class ValidationException extends AppException {

    public ValidationException(String message) {
        super(message);
    }
}
