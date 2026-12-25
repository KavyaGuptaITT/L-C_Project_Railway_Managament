package com.railway.service.security;

import com.railway.model.HashedPassword;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    void correctPasswordMatchesItsHash() {
        HashedPassword stored = hasher.hash("Secret123".toCharArray());

        assertTrue(hasher.matches("Secret123".toCharArray(), stored));
    }

    @Test
    void wrongPasswordDoesNotMatch() {
        HashedPassword stored = hasher.hash("Secret123".toCharArray());

        assertFalse(hasher.matches("Secret124".toCharArray(), stored));
    }

    @Test
    void samePasswordGetsDifferentSaltAndHash() {
        HashedPassword first = hasher.hash("Secret123".toCharArray());
        HashedPassword second = hasher.hash("Secret123".toCharArray());

        assertNotEquals(first.salt(), second.salt());
        assertNotEquals(first.hash(), second.hash());
    }

    @Test
    void hashNeverContainsThePlainPassword() {
        HashedPassword stored = hasher.hash("Secret123".toCharArray());

        assertFalse(stored.hash().contains("Secret123"));
    }
}
