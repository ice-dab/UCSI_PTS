package org.ucsiUni.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void storedFormatMatchesPbkdf2Scheme() {
        String stored = hasher.hash("Secret1234");
        String[] parts = stored.split("\\$", -1);
        assertEqualsParts(parts);
        assertTrue(stored.startsWith("pbkdf2$210000$"));
    }

    private void assertEqualsParts(String[] parts) {
        assertTrue(parts.length == 4, "expected pbkdf2$iter$salt$hash");
        assertNotEquals("", parts[2]);
        assertNotEquals("", parts[3]);
    }

    @Test
    void samePasswordHashesDifferDueToRandomSalt() {
        String first = hasher.hash("Secret1234");
        String second = hasher.hash("Secret1234");
        assertNotEquals(first, second);
    }

    @Test
    void verifyAcceptsCorrectPassword() {
        String stored = hasher.hash("Secret1234");
        assertTrue(hasher.verify("Secret1234", stored));
    }

    @Test
    void verifyRejectsWrongPassword() {
        String stored = hasher.hash("Secret1234");
        assertFalse(hasher.verify("WrongPass1", stored));
    }

    @Test
    void verifyRejectsMalformedStoredValue() {
        assertFalse(hasher.verify("Secret1234", "not-a-hash"));
        assertFalse(hasher.verify("Secret1234", null));
        assertFalse(hasher.verify(null, "pbkdf2$210000$AAAA$AAAA"));
    }
}
