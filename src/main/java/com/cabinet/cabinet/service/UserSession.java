package com.cabinet.cabinet.service;

import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;

public class UserSession {
    private static UserSession instance;
    private Utilisateur currentUser;

    private UserSession() {}

    public static synchronized UserSession getInstance() {
        if (instance == null) {
            instance = new UserSession();
        }
        return instance;
    }

    public void login(Utilisateur user) {
        this.currentUser = user;
    }

    public void logout() {
        this.currentUser = null;
    }

    public Utilisateur getCurrentUser() {
        return currentUser;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public boolean isAdmin() {
        return currentUser != null && currentUser.isAdmin();
    }

    public boolean isSecretary() {
        return currentUser != null && currentUser.isSecretary();
    }

    public void requireAdmin() {
        if (!isAdmin()) {
            throw new SecurityException("Action non autorisée : Privilèges Administrateur requis.");
        }
    }
}
