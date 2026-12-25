package com.railway.model;

/** PBKDF2 hash and the random salt used to produce it, both Base64-encoded. */
public record HashedPassword(String hash, String salt) {
}
