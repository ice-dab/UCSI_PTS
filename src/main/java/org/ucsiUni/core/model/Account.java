package org.ucsiUni.core.model;

import java.util.Objects;

/**
 * Represents a user account.
 */
public class Account {

    private final String id;
    private final String email;
    private final Role role;

    public Account(String id, String email, Role role) {
        this.id = Objects.requireNonNull(id);
        this.email = Objects.requireNonNull(email);
        this.role = Objects.requireNonNull(role);
    }

    public String getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public Role getRole() {
        return role;
    }
}