package org.ucsiUni.core.service;

import org.ucsiUni.core.model.Account;
import org.ucsiUni.core.model.Passenger;
import org.ucsiUni.core.model.PassType;
import org.ucsiUni.core.model.TravelPass;
import org.ucsiUni.core.model.StudentPassenger;
import org.ucsiUni.core.model.Role;
import org.ucsiUni.infrastructure.dao.AccountDao;
import org.ucsiUni.infrastructure.dao.PassengerDao;
import org.ucsiUni.infrastructure.dao.TravelPassDao;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.infrastructure.db.DaoBase;
import org.ucsiUni.security.LoginThrottle;
import org.ucsiUni.security.PasswordHasher;
import org.ucsiUni.security.Session;
import org.ucsiUni.shared.AppException;
import org.ucsiUni.shared.ValidationException;
import org.ucsiUni.shared.Validator;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;

/**
 * M0 Auth: login (throttled, generic failure message), passenger registration,
 * logout, profile and password changes.
 */
public class AuthService {

    /** Single generic message so attackers cannot tell unknown-email from wrong-password (AC-A6). */
    public static final String GENERIC_LOGIN_FAILURE = "Invalid email or password.";

    private final Database database;
    private final AccountDao accountDao;
    private final PassengerDao passengerDao;
    private final TravelPassDao travelPassDao;
    private final PasswordHasher passwordHasher;
    private final LoginThrottle loginThrottle;

    public AuthService(Database database, PasswordHasher passwordHasher, LoginThrottle loginThrottle) {
        this.database = database;
        this.accountDao = new AccountDao(database);
        this.passengerDao = new PassengerDao(database);
        this.travelPassDao = new TravelPassDao(database);
        this.passwordHasher = passwordHasher;
        this.loginThrottle = loginThrottle;
    }

    public Session login(String email, String password) {
        String normalizedEmail = normalizeEmail(email);
        if (normalizedEmail.isEmpty()) {
            throw new ValidationException("Please enter your name.");
        }
        if (password == null || password.isEmpty()) {
            throw new ValidationException("Please enter your password.");
        }
        if (loginThrottle.isLocked(normalizedEmail)) {
            throw new AppException("Too many failed attempts. This account is locked for "
                    + loginThrottle.remainingSeconds(normalizedEmail) + " seconds. Please try again later.");
        }
        AccountDao.AccountRow row;
        try (Connection connection = database.getConnection()) {
            row = accountDao.findByEmail(connection, normalizedEmail);
        } catch (SQLException e) {
            throw new AppException("Cannot reach the database. Please try again.", e);
        }
        if (row == null || !passwordHasher.verify(password, row.passwordHash())) {
            loginThrottle.recordFailure(normalizedEmail);
            throw new AppException(GENERIC_LOGIN_FAILURE);
        }
        loginThrottle.recordSuccess(normalizedEmail);
        Account account = row.account();
        Passenger passenger = null;
        if (account.getRole() == Role.PASSENGER) {
            passenger = loadPassengerWithPass(account);
        }
        return new Session(account, passenger);
    }

    /**
     * Sign-up with only a name, a password and the account type. The (case-insensitive) name is the login name;
     * students get a generated student id so the admin can verify them.
     */
    public Passenger registerPassenger(String name, String password, boolean student) {
        if (!Validator.nonBlank(name)) {
            throw new ValidationException("Name is required.");
        }
        validateNewPassword(password);
        String loginName = normalizeEmail(name);
        String hash = passwordHasher.hash(password);
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (accountDao.findByEmail(connection, loginName) != null) {
                    throw new ValidationException("This name is already taken. Please choose another name.");
                }
                long accountId = accountDao.insert(connection, loginName, hash, Role.PASSENGER);
                long passengerId = passengerDao.insert(connection, accountId, student, name.trim(), null,
                        student ? "TMP" + accountId : null, student ? "UCSI University" : null);
                if (student) {
                    passengerDao.assignStudentId(connection, passengerId);
                }
                connection.commit();
                Passenger passenger = passengerDao.findById(connection, passengerId);
                passengerDao.attachPass(passenger, travelPassDao.findByPassengerId(connection, passengerId));
                return passenger;
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new AppException("Registration failed. Please try again.", e);
        }
    }

    public Passenger registerPassenger(String email, String password, String fullName, String phone,
                                       boolean student, String studentId, String university) {
        String normalizedEmail = normalizeEmail(email);
        validateRegistration(normalizedEmail, password, fullName, phone, student, studentId, university);
        String hash = passwordHasher.hash(password);
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (accountDao.findByEmail(connection, normalizedEmail) != null) {
                    throw new ValidationException("An account with this email already exists.");
                }
                long accountId = accountDao.insert(connection, normalizedEmail, hash, Role.PASSENGER);
                long passengerId = passengerDao.insert(connection, accountId, student, fullName.trim(),
                        phone == null ? null : phone.trim(),
                        student ? studentId.trim() : null, student ? university.trim() : null);
                connection.commit();
                Passenger passenger = passengerDao.findById(connection, passengerId);
                passengerDao.attachPass(passenger, travelPassDao.findByPassengerId(connection, passengerId));
                return passenger;
            } catch (RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new AppException("Registration failed. Please try again.", e);
        }
    }

    public void logout(Session session) {
        if (session != null) {
            session.clear();
        }
    }

    public Passenger updateProfile(Session session, String fullName, String phone) {
        Passenger current = session.requirePassenger();
        if (!Validator.nonBlank(fullName)) {
            throw new ValidationException("Full name must not be blank.");
        }
        if (phone != null && !phone.isBlank() && !Validator.isValidPhone(phone.trim())) {
            throw new ValidationException("Phone number format is not valid.");
        }
        long passengerId = DaoBase.parseId(current.getPassengerId(), "Passenger id");
        try (Connection connection = database.getConnection()) {
            passengerDao.updateProfile(connection, passengerId, fullName.trim(),
                    phone == null ? null : phone.trim());
            Passenger updated = passengerDao.findById(connection, passengerId);
            passengerDao.attachPass(updated, travelPassDao.findByPassengerId(connection, passengerId));
            session.setPassenger(updated);
            return updated;
        } catch (SQLException e) {
            throw new AppException("Profile update failed. Please try again.", e);
        }
    }

    public void changePassword(Session session, String currentPassword, String newPassword) {
        Account account = session.requireLoggedIn();
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw new ValidationException("Please enter your current password.");
        }
        validateNewPassword(newPassword);
        long accountId = DaoBase.parseId(account.getId(), "Account id");
        try (Connection connection = database.getConnection()) {
            AccountDao.AccountRow row = accountDao.findById(connection, accountId);
            if (row == null || !passwordHasher.verify(currentPassword, row.passwordHash())) {
                throw new AppException("Current password is incorrect.");
            }
            accountDao.updatePasswordHash(connection, accountId, passwordHasher.hash(newPassword));
        } catch (SQLException e) {
            throw new AppException("Password change failed. Please try again.", e);
        }
    }

    /** Used by Pass/trip flows and registration. Never exposes java.sql to callers. */
    public Passenger loadPassengerWithPass(Account account) {
        long accountId = DaoBase.parseId(account.getId(), "Account id");
        try (Connection connection = database.getConnection()) {
            Passenger passenger = passengerDao.findByAccountId(connection, accountId);
            if (passenger != null) {
                long passengerId = DaoBase.parseId(passenger.getPassengerId(), "Passenger id");
                TravelPass pass = travelPassDao.findByPassengerId(connection, passengerId);
                if (pass == null && passenger instanceof StudentPassenger
                        && passenger.getDiscountRate().signum() > 0) {
                    // Verified students need no purchase: their concession pass opens with a zero balance.
                    java.time.LocalDate today = java.time.LocalDate.now();
                    java.time.LocalDate expiry = java.time.LocalDate.of(today.getYear(), 6, 30);
                    if (!expiry.isAfter(today)) {
                        expiry = expiry.plusYears(1);
                    }
                    travelPassDao.insert(connection, passengerId, PassType.STUDENT, java.math.BigDecimal.ZERO, expiry);
                    pass = travelPassDao.findByPassengerId(connection, passengerId);
                }
                passengerDao.attachPass(passenger, pass);
            }
            return passenger;
        } catch (SQLException e) {
            throw new AppException("Cannot load your passenger profile. Please try again.", e);
        }
    }

    private void validateRegistration(String email, String password, String fullName, String phone,
                                      boolean student, String studentId, String university) {
        if (!Validator.isValidEmail(email)) {
            throw new ValidationException("Please enter a valid email address.");
        }
        validateNewPassword(password);
        if (!Validator.nonBlank(fullName)) {
            throw new ValidationException("Full name must not be blank.");
        }
        if (phone != null && !phone.isBlank() && !Validator.isValidPhone(phone.trim())) {
            throw new ValidationException("Phone number format is not valid.");
        }
        if (student) {
            if (!Validator.nonBlank(studentId)) {
                throw new ValidationException("Student ID must not be blank for student accounts.");
            }
            if (!Validator.nonBlank(university)) {
                throw new ValidationException("University must not be blank for student accounts.");
            }
        }
    }

    private void validateNewPassword(String password) {
        if (password == null || password.length() < 8) {
            throw new ValidationException("Password must be at least 8 characters.");
        }
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
