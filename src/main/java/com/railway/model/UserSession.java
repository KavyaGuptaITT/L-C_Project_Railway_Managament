package com.railway.model;

import com.railway.model.enums.Role;

/** The user who is currently logged in. */
public record UserSession(int userId, String loginId, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
