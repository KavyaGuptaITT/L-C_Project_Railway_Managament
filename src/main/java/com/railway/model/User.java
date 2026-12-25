package com.railway.model;

import com.railway.model.enums.Role;

/** A login account (Users table). */
public record User(int userId, String loginId, HashedPassword password, Role role, boolean active) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
