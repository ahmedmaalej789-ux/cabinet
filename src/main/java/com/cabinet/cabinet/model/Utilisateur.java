package com.cabinet.cabinet.model;

public class Utilisateur {
    private int id;
    private String username;
    private String nomComplet;
    private Role role;

    public Utilisateur(int id, String username, String nomComplet, Role role) {
        this.id = id;
        this.username = username;
        this.nomComplet = nomComplet;
        this.role = role != null ? role : Role.SECRETARY;
    }

    public Utilisateur(String username, String nomComplet, Role role) {
        this(0, username, nomComplet, role);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getNomComplet() {
        return nomComplet != null && !nomComplet.isBlank() ? nomComplet : username;
    }

    public void setNomComplet(String nomComplet) {
        this.nomComplet = nomComplet;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isSecretary() {
        return role == Role.SECRETARY;
    }
}
