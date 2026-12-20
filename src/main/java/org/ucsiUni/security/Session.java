package org.ucsiUni.security;

import org.ucsiUni.core.model.Account;
import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.Role;
import org.ucsiUni.shared.AppException;

/**
 * The currently logged-in account. Created by AuthService.login and cleared on logout.
 * Admin accounts have no passenger row, so passenger is null for admins.
 */
public class Session {

    private Account account;
    private Passenger passenger;

    public Session(Account account, Passenger passenger) {
        this.account = account;
        this.passenger = passenger;
    }

    public Account getAccount() {
        return account;
    }

    public Passenger getPassenger() {
        return passenger;
    }

    public void setPassenger(Passenger passenger) {
        this.passenger = passenger;
    }

    public Role getRole() {
        return account == null ? null : account.getRole();
    }

    public boolean isLoggedIn() {
        return account != null;
    }

    public boolean isAdmin() {
        return account != null && account.getRole() == Role.ADMIN;
    }

    public void clear() {
        account = null;
        passenger = null;
    }

    public Account requireLoggedIn() {
        if (account == null) {
            throw new AppException("You must be logged in to continue.");
        }
        return account;
    }

    public Passenger requirePassenger() {
        requireLoggedIn();
        if (passenger == null) {
            throw new AppException("This action requires a passenger account.");
        }
        return passenger;
    }

    public void requireAdmin() {
        requireLoggedIn();
        if (!isAdmin()) {
            throw new AppException("Admin access is required for this action.");
        }
    }
}
