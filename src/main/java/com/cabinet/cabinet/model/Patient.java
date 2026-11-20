package com.cabinet.cabinet.model;

import java.time.LocalDate;

public class Patient {
    private String telephone;
    private String nom;
    private String prenom;
    private LocalDate dateNaissance;

    public Patient(String telephone, String nom, String prenom, LocalDate dateNaissance) {
        this.telephone = telephone;
        this.nom = nom;
        this.prenom = prenom;
        this.dateNaissance = dateNaissance;
    }

    public String getTelephone()          { return telephone; }
    public String getNom()                { return nom; }
    public String getPrenom()             { return prenom; }
    public LocalDate getDateNaissance()   { return dateNaissance; }
}
