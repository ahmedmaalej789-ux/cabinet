package com.cabinet.cabinet.service;

import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.RendezVous;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class DoctorReassignmentServiceTest {

    private DoctorReassignmentService service;
    private Medecin docToDelete;
    private Medecin docCardio1;
    private Medecin docCardio2;
    private Medecin docDentiste;

    @BeforeEach
    void setUp() {
        service = new DoctorReassignmentService(null, null);

        docToDelete = new Medecin("MED-DEL", "Dupont", "Jean", "Cardiologie", "0600000001");
        docCardio1 = new Medecin("MED-CAR1", "Martin", "Alice", "Cardiologie", "0600000002");
        docCardio2 = new Medecin("MED-CAR2", "Bernard", "Bob", "Cardiologie", "0600000003");
        docDentiste = new Medecin("MED-DEN", "Durand", "Claire", "Dentiste", "0600000004");
    }

    @AfterEach
    void clearSession() {
        UserSession.getInstance().logout();
    }

    @Test
    @DisplayName("Overlap condition: newStart < existingEnd && newEnd > existingStart")
    void testOverlapCondition() {
        LocalDateTime baseStart = LocalDateTime.of(2026, 11, 20, 10, 0);
        LocalDateTime baseEnd = baseStart.plusMinutes(30); // 10:00 - 10:30

        // 1. Partial overlap: 10:15 - 10:45 vs 10:00 - 10:30
        LocalDateTime overlapStart1 = LocalDateTime.of(2026, 11, 20, 10, 15);
        LocalDateTime overlapEnd1 = overlapStart1.plusMinutes(30);
        assertTrue(DoctorReassignmentService.isOverlapping(overlapStart1, overlapEnd1, baseStart, baseEnd),
                "10:15-10:45 should overlap with 10:00-10:30");

        // 2. Exact same slot: 10:00 - 10:30
        assertTrue(DoctorReassignmentService.isOverlapping(baseStart, baseEnd, baseStart, baseEnd),
                "Identical slots should overlap");

        // 3. Adjacent back-to-back: 10:30 - 11:00 vs 10:00 - 10:30
        LocalDateTime adjacentStart = LocalDateTime.of(2026, 11, 20, 10, 30);
        LocalDateTime adjacentEnd = adjacentStart.plusMinutes(30);
        assertFalse(DoctorReassignmentService.isOverlapping(adjacentStart, adjacentEnd, baseStart, baseEnd),
                "Back-to-back slots (10:30-11:00 and 10:00-10:30) must NOT overlap");

        // 4. Preceding adjacent: 09:30 - 10:00 vs 10:00 - 10:30
        LocalDateTime beforeStart = LocalDateTime.of(2026, 11, 20, 9, 30);
        LocalDateTime beforeEnd = beforeStart.plusMinutes(30);
        assertFalse(DoctorReassignmentService.isOverlapping(beforeStart, beforeEnd, baseStart, baseEnd),
                "Preceding adjacent slots (09:30-10:00 and 10:00-10:30) must NOT overlap");

        // 5. Enclosing slot: 09:00 - 11:00 vs 10:00 - 10:30
        LocalDateTime encStart = LocalDateTime.of(2026, 11, 20, 9, 0);
        LocalDateTime encEnd = LocalDateTime.of(2026, 11, 20, 11, 0);
        assertTrue(DoctorReassignmentService.isOverlapping(encStart, encEnd, baseStart, baseEnd),
                "Enclosing slot should overlap");
    }

    @Test
    @DisplayName("Scenario A: Doctor with 0 appointments returns hasNoAppointments=true and isFullyReassignable=true")
    void testDoctorWithNoAppointments() {
        ReassignmentPlan plan = service.calculateReassignment(
                docToDelete,
                Collections.emptyList(),
                List.of(docToDelete, docCardio1),
                Collections.emptyMap()
        );

        assertTrue(plan.hasNoAppointments());
        assertTrue(plan.isFullyReassignable());
        assertEquals(0, plan.getTotalAppointmentsCount());
        assertTrue(plan.getAssignments().isEmpty());
        assertTrue(plan.getUnassignedAppointments().isEmpty());
    }

    @Test
    @DisplayName("Scenario B: Doctor with appointments successfully reassigned to same specialty doctor")
    void testSuccessfulReassignment() {
        LocalDateTime dt1 = LocalDateTime.of(2026, 11, 20, 9, 0);
        LocalDateTime dt2 = LocalDateTime.of(2026, 11, 20, 10, 0);

        RendezVous rdv1 = new RendezVous(1, docToDelete.getMatricule(), "0611111111", dt1, "Planifié", "Dupont Jean", "Cardiologie", "Patient Un");
        RendezVous rdv2 = new RendezVous(2, docToDelete.getMatricule(), "0622222222", dt2, "Planifié", "Dupont Jean", "Cardiologie", "Patient Deux");

        List<Medecin> allDoctors = List.of(docToDelete, docCardio1, docDentiste);

        ReassignmentPlan plan = service.calculateReassignment(
                docToDelete,
                List.of(rdv1, rdv2),
                allDoctors,
                Collections.emptyMap()
        );

        assertTrue(plan.isFullyReassignable());
        assertEquals(2, plan.getAssignments().size());
        assertEquals(0, plan.getUnassignedAppointments().size());
        assertEquals(docCardio1.getMatricule(), plan.getAssignments().get(0).replacementDoctor().getMatricule());
        assertEquals(docCardio1.getMatricule(), plan.getAssignments().get(1).replacementDoctor().getMatricule());
    }

    @Test
    @DisplayName("Scenario C: No doctor with same specialty exists")
    void testNoDoctorWithSameSpecialty() {
        LocalDateTime dt = LocalDateTime.of(2026, 11, 20, 9, 0);
        RendezVous rdv = new RendezVous(1, docToDelete.getMatricule(), "0611111111", dt, "Planifié", "Dupont Jean", "Cardiologie", "Patient Un");

        // Only dentist exists, no other cardiologue
        List<Medecin> allDoctors = List.of(docToDelete, docDentiste);

        ReassignmentPlan plan = service.calculateReassignment(
                docToDelete,
                List.of(rdv),
                allDoctors,
                Collections.emptyMap()
        );

        assertFalse(plan.isFullyReassignable());
        assertEquals(1, plan.getUnassignedAppointments().size());
        assertTrue(plan.getAssignments().isEmpty());
        assertTrue(plan.getUnassignedAppointments().get(0).reason().contains("Cardiologie"));
    }

    @Test
    @DisplayName("Scenario C: All candidate doctors have schedule conflicts on that slot")
    void testConflictWithAllCandidateDoctors() {
        LocalDateTime dt = LocalDateTime.of(2026, 11, 20, 10, 0);
        RendezVous rdvToReassign = new RendezVous(1, docToDelete.getMatricule(), "0611111111", dt, "Planifié", "Dupont Jean", "Cardiologie", "Patient Un");

        // Both docCardio1 and docCardio2 have conflicting appointments at 10:00
        RendezVous existing1 = new RendezVous(101, docCardio1.getMatricule(), "0633333333", dt, "Planifié", "Martin Alice", "Cardiologie", "Patient Trois");
        RendezVous existing2 = new RendezVous(102, docCardio2.getMatricule(), "0644444444", dt, "Planifié", "Bernard Bob", "Cardiologie", "Patient Quatre");

        Map<String, List<RendezVous>> existingMap = new HashMap<>();
        existingMap.put(docCardio1.getMatricule(), List.of(existing1));
        existingMap.put(docCardio2.getMatricule(), List.of(existing2));

        List<Medecin> allDoctors = List.of(docToDelete, docCardio1, docCardio2);

        ReassignmentPlan plan = service.calculateReassignment(
                docToDelete,
                List.of(rdvToReassign),
                allDoctors,
                existingMap
        );

        assertFalse(plan.isFullyReassignable());
        assertEquals(1, plan.getUnassignedAppointments().size());
        assertTrue(plan.getAssignments().isEmpty());
        assertTrue(plan.getUnassignedAppointments().get(0).reason().contains("Conflit d'horaire"));
    }

    @Test
    @DisplayName("Workload balancing: prioritize doctor with fewest appointments on that day")
    void testWorkloadDistribution() {
        LocalDate date = LocalDate.of(2026, 11, 20);
        LocalDateTime slot1 = LocalDateTime.of(date, LocalTime.of(9, 0));
        LocalDateTime slot2 = LocalDateTime.of(date, LocalTime.of(9, 30));

        // docCardio1 already has 2 appointments on that day, docCardio2 has 0
        RendezVous c1_rdv1 = new RendezVous(10, docCardio1.getMatricule(), "061", LocalDateTime.of(date, LocalTime.of(14, 0)), "Planifié", "Martin Alice", "Cardiologie", "P1");
        RendezVous c1_rdv2 = new RendezVous(11, docCardio1.getMatricule(), "062", LocalDateTime.of(date, LocalTime.of(15, 0)), "Planifié", "Martin Alice", "Cardiologie", "P2");

        Map<String, List<RendezVous>> existingMap = new HashMap<>();
        existingMap.put(docCardio1.getMatricule(), List.of(c1_rdv1, c1_rdv2));
        existingMap.put(docCardio2.getMatricule(), Collections.emptyList());

        RendezVous toReassign1 = new RendezVous(1, docToDelete.getMatricule(), "063", slot1, "Planifié", "Dupont Jean", "Cardiologie", "P3");
        RendezVous toReassign2 = new RendezVous(2, docToDelete.getMatricule(), "064", slot2, "Planifié", "Dupont Jean", "Cardiologie", "P4");

        List<Medecin> allDoctors = List.of(docToDelete, docCardio1, docCardio2);

        ReassignmentPlan plan = service.calculateReassignment(
                docToDelete,
                List.of(toReassign1, toReassign2),
                allDoctors,
                existingMap
        );

        assertTrue(plan.isFullyReassignable());
        assertEquals(2, plan.getAssignments().size());

        // First appointment should go to docCardio2 (0 appointments vs 2 for docCardio1)
        assertEquals(docCardio2.getMatricule(), plan.getAssignments().get(0).replacementDoctor().getMatricule());
        // Second appointment should ALSO go to docCardio2 (now 1 appointment vs 2 for docCardio1)
        assertEquals(docCardio2.getMatricule(), plan.getAssignments().get(1).replacementDoctor().getMatricule());
    }

    @Test
    @DisplayName("Subsequent assignment tracking: newly assigned appointment prevents overlapping reassignments")
    void testSubsequentAssignmentTracking() {
        LocalDateTime slot = LocalDateTime.of(2026, 11, 20, 10, 0);

        // Two appointments to reassign from doctorToDelete at the EXACT SAME time (or overlapping)
        RendezVous rdv1 = new RendezVous(1, docToDelete.getMatricule(), "061", slot, "Planifié", "Dupont Jean", "Cardiologie", "P1");
        RendezVous rdv2 = new RendezVous(2, docToDelete.getMatricule(), "062", slot, "Planifié", "Dupont Jean", "Cardiologie", "P2");

        // Only ONE candidate doctor exists: docCardio1
        List<Medecin> allDoctors = List.of(docToDelete, docCardio1);

        ReassignmentPlan plan = service.calculateReassignment(
                docToDelete,
                List.of(rdv1, rdv2),
                allDoctors,
                Collections.emptyMap()
        );

        // First appointment can be assigned to docCardio1, but second cannot because docCardio1 is now booked at 10:00!
        assertFalse(plan.isFullyReassignable());
        assertEquals(1, plan.getAssignments().size());
        assertEquals(1, plan.getUnassignedAppointments().size());
        assertEquals(rdv2.getId(), plan.getUnassignedAppointments().get(0).appointment().getId());
    }

    @Test
    @DisplayName("All-or-Nothing check: partial failure makes whole plan non-reassignable")
    void testAllOrNothingGuarantee() {
        UserSession.getInstance().login(new Utilisateur("test-admin", "Test Admin", Role.ADMIN));
        LocalDateTime availableSlot = LocalDateTime.of(2026, 11, 20, 9, 0);
        LocalDateTime busySlot = LocalDateTime.of(2026, 11, 20, 10, 0);

        RendezVous rdv1 = new RendezVous(1, docToDelete.getMatricule(), "061", availableSlot, "Planifié", "Dupont Jean", "Cardiologie", "P1");
        RendezVous rdv2 = new RendezVous(2, docToDelete.getMatricule(), "062", busySlot, "Planifié", "Dupont Jean", "Cardiologie", "P2");

        // docCardio1 is busy at 10:00
        RendezVous busy = new RendezVous(99, docCardio1.getMatricule(), "069", busySlot, "Planifié", "Martin Alice", "Cardiologie", "P99");
        Map<String, List<RendezVous>> existingMap = Map.of(docCardio1.getMatricule(), List.of(busy));

        ReassignmentPlan plan = service.calculateReassignment(
                docToDelete,
                List.of(rdv1, rdv2),
                List.of(docToDelete, docCardio1),
                existingMap
        );

        assertFalse(plan.isFullyReassignable());
        assertEquals(1, plan.getAssignments().size());
        assertEquals(1, plan.getUnassignedAppointments().size());
        assertThrows(IllegalStateException.class, () -> service.executeReassignment(plan));
    }
}
