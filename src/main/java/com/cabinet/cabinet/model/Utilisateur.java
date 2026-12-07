package com.cabinet.cabinet.model;

public class Utilisateur {
    private int id;
    private String username;
    private String nomComplet;
    private Role role;
    private String matriculeMedecin;
    private String nomMedecin;
    private String specialiteMedecin;

    public Utilisateur(int id, String username, String nomComplet, Role role) {
        this(id, username, nomComplet, role, null);
    }

    public Utilisateur(
            int id, String username, String nomComplet, Role role, String matriculeMedecin) {
        this(id, username, nomComplet, role, matriculeMedecin, null, null);
    }

    public Utilisateur(
            int id, String username, String nomComplet, Role role, String matriculeMedecin,
            String nomMedecin, String specialiteMedecin) {
        this.id = id;
        this.username = username;
        this.nomComplet = nomComplet;
        this.role = role != null ? role : Role.SECRETARY;
        this.matriculeMedecin = matriculeMedecin;
        this.nomMedecin = nomMedecin;
        this.specialiteMedecin = specialiteMedecin;
    }

    public Utilisateur(String username, String nomComplet, Role role) {
        this(0, username, nomComplet, role);
    }

    public Utilisateur(String username, String nomComplet, Role role, String matriculeMedecin) {
        this(0, username, nomComplet, role, matriculeMedecin);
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

    public boolean isDoctor() {
        return role == Role.DOCTOR;
    }

    public String getMatriculeMedecin() {
        return matriculeMedecin;
    }

    public String getNomMedecin() {
        return nomMedecin;
    }

    public String getSpecialiteMedecin() {
        return specialiteMedecin;
    }

    public String getMedecinDisplay() {
        if (nomMedecin == null || nomMedecin.isBlank()) return "—";
        return "Dr. " + nomMedecin
                + (specialiteMedecin == null || specialiteMedecin.isBlank()
                        ? "" : " · " + specialiteMedecin);
    }
}
