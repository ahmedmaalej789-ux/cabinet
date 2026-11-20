package com.cabinet.cabinet.service;

import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.model.RendezVous;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class ExportService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Exports appointments to CSV with UTF-8 BOM for full compatibility with Excel.
     */
    public void exportAppointmentsToCsv(List<RendezVous> appointments, File file) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(file);
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(fos, StandardCharsets.UTF_8))) {
            
            // Write UTF-8 BOM
            fos.write(0xEF);
            fos.write(0xBB);
            fos.write(0xBF);

            // Headers
            writer.write("ID;Date;Heure;Patient;Telephone Patient;Medecin;Specialite;Statut\n");

            for (RendezVous rdv : appointments) {
                String line = String.format("%d;%s;%s;%s;%s;%s;%s;%s\n",
                        rdv.getId(),
                        escapeCsv(DATE_FMT.format(rdv.getDateHeure())),
                        escapeCsv(TIME_FMT.format(rdv.getDateHeure())),
                        escapeCsv(rdv.getPatientNom()),
                        escapeCsv(rdv.getTelephonePatient()),
                        escapeCsv(rdv.getMedecinNom()),
                        escapeCsv(rdv.getSpecialite()),
                        escapeCsv(rdv.getStatut()));
                writer.write(line);
            }
            writer.flush();
        }
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(";") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    /**
     * Generates a professional multi-page or single-page PDF report for appointments.
     */
    public void exportAppointmentsReportPdf(List<RendezVous> appointments, String filterTitle, File file) throws IOException {
        SimplePdfGenerator pdf = new SimplePdfGenerator();
        int rowsPerPage = 22;
        int totalRows = appointments != null ? appointments.size() : 0;
        int totalPages = Math.max(1, (int) Math.ceil((double) totalRows / rowsPerPage));

        for (int pageIdx = 0; pageIdx < totalPages; pageIdx++) {
            SimplePdfGenerator.PdfPage page = pdf.addA4Page();
            double width = page.getWidth();
            double height = page.getHeight();

            // Header Banner
            page.drawRect(0, height - 90, width, 90, 0.08, 0.15, 0.28, true, false); // Navy banner
            page.drawText("CABINET MEDICAL AURAHEALTH", 40, height - 38, "F2", 18, 1.0, 1.0, 1.0);
            page.drawText("RAPPORT CLINIQUE DES RENDEZ-VOUS", 40, height - 58, "F1", 11, 0.75, 0.85, 0.95);
            page.drawText("Date d'emission : " + DATETIME_FMT.format(LocalDateTime.now()), 380, height - 38, "F1", 9, 0.8, 0.85, 0.95);
            page.drawText("Filtre : " + (filterTitle != null ? filterTitle : "Tous"), 380, height - 52, "F1", 9, 0.8, 0.85, 0.95);

            // Table Header Bar
            double tableTopY = height - 120;
            page.drawRect(36, tableTopY - 22, width - 72, 22, 0.92, 0.94, 0.97, true, true);

            page.drawText("DATE & HEURE", 44, tableTopY - 15, "F2", 9, 0.15, 0.2, 0.3);
            page.drawText("PATIENT", 145, tableTopY - 15, "F2", 9, 0.15, 0.2, 0.3);
            page.drawText("TELEPHONE", 245, tableTopY - 15, "F2", 9, 0.15, 0.2, 0.3);
            page.drawText("PRATICIEN", 340, tableTopY - 15, "F2", 9, 0.15, 0.2, 0.3);
            page.drawText("SPECIALITE", 435, tableTopY - 15, "F2", 9, 0.15, 0.2, 0.3);
            page.drawText("STATUT", 515, tableTopY - 15, "F2", 9, 0.15, 0.2, 0.3);

            // Table Rows
            double rowY = tableTopY - 22;
            int startIdx = pageIdx * rowsPerPage;
            int endIdx = Math.min(startIdx + rowsPerPage, totalRows);

            for (int i = startIdx; i < endIdx; i++) {
                RendezVous r = appointments.get(i);
                double rowH = 24;
                rowY -= rowH;

                boolean even = (i % 2 == 0);
                if (even) {
                    page.drawRect(36, rowY, width - 72, rowH, 0.98, 0.98, 0.99, true, false);
                }
                page.drawLine(36, rowY, width - 36, rowY, 0.88, 0.90, 0.92, 0.5);

                String dt = DATETIME_FMT.format(r.getDateHeure());
                page.drawText(dt, 44, rowY + 7, "F1", 8.5, 0.2, 0.2, 0.2);
                page.drawText(truncate(r.getPatientNom(), 16), 145, rowY + 7, "F2", 8.5, 0.1, 0.1, 0.1);
                page.drawText(r.getTelephonePatient() != null ? r.getTelephonePatient() : "", 245, rowY + 7, "F1", 8.5, 0.3, 0.3, 0.3);
                page.drawText("Dr. " + truncate(r.getMedecinNom(), 14), 340, rowY + 7, "F1", 8.5, 0.2, 0.2, 0.2);
                page.drawText(truncate(r.getSpecialite(), 12), 435, rowY + 7, "F1", 8.5, 0.3, 0.3, 0.3);

                // Status chip
                String st = r.getStatut();
                if ("Effectué".equalsIgnoreCase(st)) {
                    page.drawText("Effectue", 515, rowY + 7, "F2", 8.5, 0.05, 0.6, 0.35);
                } else if ("Annulé".equalsIgnoreCase(st)) {
                    page.drawText("Annule", 515, rowY + 7, "F2", 8.5, 0.8, 0.2, 0.2);
                } else {
                    page.drawText("Planifie", 515, rowY + 7, "F2", 8.5, 0.1, 0.45, 0.85);
                }
            }

            // Outer border
            page.drawRect(36, rowY, width - 72, (tableTopY - rowY), 0.75, 0.8, 0.85, false, true);

            // Footer
            page.drawLine(36, 45, width - 36, 45, 0.85, 0.85, 0.85, 0.5);
            page.drawText("Document confidentiel et a usage interne exclusivement - AuraHealth Medical Systems", 40, 32, "F3", 8, 0.5, 0.5, 0.5);
            page.drawText(String.format("Page %d / %d", pageIdx + 1, totalPages), (width - 90), 32, "F1", 8, 0.4, 0.4, 0.4);
        }

        pdf.save(file);
    }

    /**
     * Generates a patient appointment slip ("Fiche de Convocation Médicale").
     */
    public void exportPatientAppointmentSlipPdf(RendezVous rdv, Patient patient, File file) throws IOException {
        SimplePdfGenerator pdf = new SimplePdfGenerator();
        SimplePdfGenerator.PdfPage page = pdf.addA4Page();
        double width = page.getWidth();
        double height = page.getHeight();

        // Header Background
        page.drawRect(0, height - 120, width, 120, 0.06, 0.20, 0.38, true, false);
        page.drawText("CABINET MEDICAL AURAHEALTH", 45, height - 48, "F2", 22, 1.0, 1.0, 1.0);
        page.drawText("FICHE DE CONFIRMATION DE RENDEZ-VOUS", 45, height - 74, "F1", 13, 0.8, 0.9, 1.0);
        page.drawText("Ref RDV #" + rdv.getId(), width - 150, height - 48, "F2", 11, 0.9, 0.95, 1.0);
        page.drawText("Edite le " + DATE_FMT.format(LocalDate.now()), width - 150, height - 68, "F1", 9, 0.7, 0.8, 0.9);

        // Main Container Card
        double cardTop = height - 150;
        page.drawRect(40, cardTop - 520, width - 80, 520, 0.98, 0.99, 1.0, true, true);
        page.drawLine(40, cardTop - 520, width - 40, cardTop - 520, 0.8, 0.85, 0.9, 1);

        // Section 1: Patient Information
        double sec1Y = cardTop - 35;
        page.drawText("1. INFORMATIONS DU PATIENT", 60, sec1Y, "F2", 12, 0.08, 0.25, 0.45);
        page.drawLine(60, sec1Y - 6, width - 60, sec1Y - 6, 0.85, 0.9, 0.95, 1);

        double pBoxY = sec1Y - 95;
        page.drawRect(60, pBoxY, width - 120, 80, 0.94, 0.96, 0.98, true, true);

        String pNom = (patient != null) ? (patient.getNom() + " " + patient.getPrenom()) : rdv.getPatientNom();
        String pTel = (patient != null) ? patient.getTelephone() : rdv.getTelephonePatient();
        String pDob = (patient != null && patient.getDateNaissance() != null) ? DATE_FMT.format(patient.getDateNaissance()) : "Non specifiee";

        page.drawText("Nom complet :", 75, pBoxY + 54, "F2", 10, 0.3, 0.3, 0.3);
        page.drawText(pNom, 160, pBoxY + 54, "F2", 11, 0.1, 0.1, 0.1);

        page.drawText("Telephone :", 75, pBoxY + 30, "F2", 10, 0.3, 0.3, 0.3);
        page.drawText(pTel, 160, pBoxY + 30, "F1", 10.5, 0.1, 0.1, 0.1);

        page.drawText("Date de naissance :", 75, pBoxY + 10, "F2", 10, 0.3, 0.3, 0.3);
        page.drawText(pDob, 185, pBoxY + 10, "F1", 10, 0.1, 0.1, 0.1);

        // Section 2: Appointment Information
        double sec2Y = pBoxY - 40;
        page.drawText("2. DETAILS DE LA CONSULTATION", 60, sec2Y, "F2", 12, 0.08, 0.25, 0.45);
        page.drawLine(60, sec2Y - 6, width - 60, sec2Y - 6, 0.85, 0.9, 0.95, 1);

        double aBoxY = sec2Y - 110;
        page.drawRect(60, aBoxY, width - 120, 95, 0.93, 0.97, 0.94, true, true);

        page.drawText("Medecin traitant :", 75, aBoxY + 70, "F2", 10.5, 0.2, 0.2, 0.2);
        page.drawText("Dr. " + rdv.getMedecinNom(), 180, aBoxY + 70, "F2", 12, 0.05, 0.35, 0.2);

        page.drawText("Specialite :", 75, aBoxY + 48, "F2", 10, 0.3, 0.3, 0.3);
        page.drawText(rdv.getSpecialite(), 180, aBoxY + 48, "F1", 10.5, 0.1, 0.1, 0.1);

        page.drawText("Date & Heure :", 75, aBoxY + 26, "F2", 10, 0.3, 0.3, 0.3);
        page.drawText(DATETIME_FMT.format(rdv.getDateHeure()), 180, aBoxY + 26, "F2", 11.5, 0.1, 0.3, 0.7);

        page.drawText("Statut du rendez-vous :", 75, aBoxY + 6, "F2", 10, 0.3, 0.3, 0.3);
        page.drawText(rdv.getStatut(), 210, aBoxY + 6, "F2", 10, 0.1, 0.5, 0.2);

        // Section 3: Instructions & Practical Information
        double sec3Y = aBoxY - 35;
        page.drawText("3. CONSIGNES & RECOMMANDATIONS IMPORTANTES", 60, sec3Y, "F2", 11, 0.2, 0.3, 0.4);
        page.drawLine(60, sec3Y - 6, width - 60, sec3Y - 6, 0.85, 0.9, 0.95, 1);

        page.drawText("- Merci de vous presenter a l'accueil 10 minutes avant l'heure fixee.", 70, sec3Y - 24, "F1", 9, 0.3, 0.3, 0.3);
        page.drawText("- Veuillez vous munir de votre carte d'identite et de vos ordonnances recentes.", 70, sec3Y - 40, "F1", 9, 0.3, 0.3, 0.3);
        page.drawText("- En cas d'empechement, merci d'annuler ou de decaler au moins 24h a l'avance.", 70, sec3Y - 56, "F1", 9, 0.3, 0.3, 0.3);

        // Stamp and Signature Area
        double stampY = sec3Y - 150;
        page.drawRect(width - 240, stampY, 175, 75, 0.96, 0.96, 0.96, false, true);
        page.drawText("Cachet & Signature du Cabinet", width - 230, stampY + 58, "F3", 8.5, 0.5, 0.5, 0.5);

        // Footer
        page.drawLine(40, 50, width - 40, 50, 0.85, 0.85, 0.85, 0.5);
        page.drawText("AuraHealth Medical - Centre de Consultations et de Soins Specialises", 45, 35, "F2", 8.5, 0.4, 0.4, 0.4);
        page.drawText("Tel: +33 1 40 50 60 70 | Courriel: contact@aurahealth-cabinet.fr", 45, 22, "F1", 8, 0.5, 0.5, 0.5);

        pdf.save(file);
    }

    private String truncate(String s, int maxLen) {
        if (s == null) return "";
        if (s.length() <= maxLen) return s;
        return s.substring(0, maxLen - 1) + ".";
    }
}
