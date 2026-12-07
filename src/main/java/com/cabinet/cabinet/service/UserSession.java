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

    public boolean isDoctor() {
        return currentUser != null && currentUser.isDoctor();
    }

    public void requireClinicalAccess() {
        if (!isAdmin() && !isDoctor()) {
            throw new SecurityException(
                    "Action non autorisée : accès au dossier médical réservé.");
        }
    }

    public void requirePatientAdministration() {
        if (!isAdmin() && !isSecretary()) {
            throw new SecurityException(
                    "Action non autorisée : gestion administrative des patients réservée.");
        }
    }

    public void requireAppointmentManagement() {
        if (!isAdmin() && !isSecretary()) {
            throw new SecurityException(
                    "Action non autorisée : gestion des rendez-vous réservée.");
        }
    }

    public void requireAdmin() {
        if (!isAdmin()) {
            throw new SecurityException("Action non autorisée : Privilèges Administrateur requis.");
        }
    }
}
