package com.cabinet.cabinet.service;

import com.cabinet.cabinet.model.Patient;
import com.cabinet.cabinet.model.Prescription;
import com.cabinet.cabinet.model.PrescriptionItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PrescriptionPdfExportTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void exportsPrintablePrescriptionContainingRealPatientAndMedicationValues()
            throws Exception {
        Patient patient = new Patient("5550100", "Dupont", "Alice",
                LocalDate.of(1980, 5, 12));
        Prescription prescription = new Prescription(7, "CUR-TEST-123", 4,
                patient.getTelephone(), "Alice Dupont", "D-1", "Martin Claire",
                "Cardiologie", LocalDateTime.of(2026, 12, 1, 10, 0),
                LocalDateTime.of(2026, 12, 1, 10, 15), "Suivre les instructions",
                "ISSUED", null,
                List.of(new PrescriptionItem("Medication Example", "10 mg",
                        "Deux fois par jour", "7 jours", "Orale", "Avec un repas")));
        Path output = temporaryDirectory.resolve("prescription.pdf");

        new ExportService().exportPrescriptionPdf(prescription, patient, output.toFile());

        byte[] pdf = Files.readAllBytes(output);
        String content = new String(pdf, StandardCharsets.ISO_8859_1);
        assertTrue(content.startsWith("%PDF-"));
        assertTrue(content.contains("CUR-TEST-123"));
        assertTrue(content.contains("Medication Example"));
        assertTrue(content.contains("5550100"));
    }
}
