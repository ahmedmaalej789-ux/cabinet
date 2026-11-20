package com.cabinet.cabinet.model;

import java.time.LocalDateTime;

public class RendezVous {
    private final int id;
    private final String matriculeMedecin;
    private final String telephonePatient;
    private final LocalDateTime dateHeure;
    private final String statut;
    private final String medecinNom;    // "Nom Prénom", for display
    private final String specialite;
    private final String patientNom;    // "Nom Prénom", for display

    public RendezVous(int id, String matriculeMedecin, String telephonePatient,
                      LocalDateTime dateHeure, String statut,
                      String medecinNom, String specialite, String patientNom) {
        this.id = id;
        this.matriculeMedecin = matriculeMedecin;
        this.telephonePatient = telephonePatient;
        this.dateHeure = dateHeure;
        this.statut = statut;
        this.medecinNom = medecinNom;
        this.specialite = specialite;
        this.patientNom = patientNom;
    }

    public int getId()                    { return id; }
    public String getMatriculeMedecin()   { return matriculeMedecin; }
    public String getTelephonePatient()   { return telephonePatient; }
    public LocalDateTime getDateHeure()   { return dateHeure; }
    public String getStatut()             { return statut; }
    public String getMedecinNom()         { return medecinNom; }
    public String getSpecialite()         { return specialite; }
    public String getPatientNom()         { return patientNom; }
}
