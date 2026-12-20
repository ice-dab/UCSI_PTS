package org.ucsiUni.core.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Represents a passenger in the system.
 */
public class Passenger {

    private final String passengerId;
    private final String name;
    private final String email;
    private final String phone;
    private TravelPass travelPass;
    private final BigDecimal discountRate;

    public Passenger(String passengerId, String name, String email, String phone) {
        this(passengerId, name, email, phone, BigDecimal.ZERO);
    }

    protected Passenger(String passengerId, String name, String email, String phone,
                        BigDecimal discountRate) {
        this.passengerId = Objects.requireNonNull(passengerId);
        this.name = Objects.requireNonNull(name);
        this.email = Objects.requireNonNull(email);
        this.phone = phone; // optional at sign-up
        this.discountRate = discountRate;
    }

    public String getPassengerId() {
        return passengerId;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public TravelPass getTravelPass() {
        return travelPass;
    }

    public void setTravelPass(TravelPass travelPass) {
        this.travelPass = travelPass;
    }

    public BigDecimal getDiscountRate() {
        return discountRate;
    }
}