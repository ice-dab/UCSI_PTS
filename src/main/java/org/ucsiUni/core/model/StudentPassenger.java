package org.ucsiUni.core.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Represents a university student passenger with a reduced discount rate.
 */
public class StudentPassenger extends Passenger {

    private final String studentId;
    private final String university;

    public String getStudentId() {
        return studentId;
    }

    public String getUniversity() {
        return university;
    }

    public StudentPassenger(String passengerId, String name, String email, String phone,
                            TravelPass travelPass, String studentId, String university,
                            BigDecimal discountRate) {
        super(passengerId, name, email, phone,
                Objects.requireNonNull(discountRate, "discountRate cannot be null"));
        this.studentId = Objects.requireNonNull(studentId);
        this.university = Objects.requireNonNull(university);
        setTravelPass(travelPass);
    }
}
