package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.RendezVous;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class PatientHistoryService {
    private final RendezVousDAO rendezVousDAO;

    public PatientHistoryService() {
        this(new RendezVousDAO());
    }

    public PatientHistoryService(RendezVousDAO rendezVousDAO) {
        this.rendezVousDAO = rendezVousDAO;
    }

    public List<RendezVous> getHistory(
            String telephone,
            LocalDate from,
            LocalDate to,
            String matriculeMedecin,
            String status) throws SQLException {
        UserSession session = UserSession.getInstance();
        if (!session.isAdmin() && !session.isSecretary()) {
            throw new SecurityException("Action non autorisee.");
        }
        if (telephone == null || telephone.isBlank()) {
            throw new IllegalArgumentException("Telephone du patient requis.");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException(
                    "La date de debut ne peut pas etre apres la date de fin.");
        }
        return rendezVousDAO.findByPatient(
                telephone, from, to,
                normalize(matriculeMedecin),
                normalize(status));
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
