package org.ucsiUni.security;

import org.junit.jupiter.api.Test;
import org.ucsiUni.core.service.AuthService;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** AC-A6 guard: the generic login failure wording is a fixed shared contract. */
class GenericLoginFailureTest {

    @Test
    void genericLoginFailureMessageIsFixedWording() {
        assertEquals("Invalid email or password.", AuthService.GENERIC_LOGIN_FAILURE);
    }
}
