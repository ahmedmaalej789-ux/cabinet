package com.cabinet.cabinet.model;

public class Medecin {
    private String matricule;
    private String nom;
    private String prenom;
    private String specialite;
    private String telephone;

    public Medecin(String matricule, String nom, String prenom,
                   String specialite, String telephone) {
        this.matricule = matricule;
        this.nom = nom;
        this.prenom = prenom;
        this.specialite = specialite;
        this.telephone = telephone;
    }

    public String getMatricule()  { return matricule; }
    public String getNom()        { return nom; }
    public String getPrenom()     { return prenom; }
    public String getSpecialite() { return specialite; }
    public String getTelephone()  { return telephone; }

    public void setNom(String nom)               { this.nom = nom; }
    public void setPrenom(String prenom)         { this.prenom = prenom; }
    public void setSpecialite(String specialite) { this.specialite = specialite; }
    public void setTelephone(String telephone)   { this.telephone = telephone; }
}