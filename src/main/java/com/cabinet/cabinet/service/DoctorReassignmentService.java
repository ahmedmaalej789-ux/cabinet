package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DBConnection;
import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.dao.RendezVousDAO;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.RendezVous;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class DoctorReassignmentService {

    public static final Duration DEFAULT_APPOINTMENT_DURATION = Duration.ofMinutes(30);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final MedecinDAO medecinDAO;
    private final RendezVousDAO rendezVousDAO;
    private final AuditService auditService = new AuditService();

    public record TimeSlot(LocalDateTime start, LocalDateTime end) {
        public boolean overlapsWith(TimeSlot other) {
            return isOverlapping(this.start, this.end, other.start, other.end);
        }
    }

    public DoctorReassignmentService() {
        this(new MedecinDAO(), new RendezVousDAO());
    }

    public DoctorReassignmentService(MedecinDAO medecinDAO, RendezVousDAO rendezVousDAO) {
        this.medecinDAO = medecinDAO;
        this.rendezVousDAO = rendezVousDAO;
    }

    /**
     * Overlap condition: newStart < existingEnd && newEnd > existingStart
     */
    public static boolean isOverlapping(LocalDateTime start1, LocalDateTime end1,
                                       LocalDateTime start2, LocalDateTime end2) {
        return start1.isBefore(end2) && end1.isAfter(start2);
    }

    /**
     * Calculates the reassignment plan by fetching data from the database.
     */
    public ReassignmentPlan calculateReassignment(Medecin doctorToDelete) throws SQLException {
        UserSession.getInstance().requireAdmin();
        List<RendezVous> doctorAppointments = rendezVousDAO.findByMedecin(doctorToDelete.getMatricule());
        if (doctorAppointments.isEmpty()) {
            return new ReassignmentPlan(doctorToDelete, Collections.emptyList(), Collections.emptyList(), 0);
        }

        List<Medecin> allDoctors = medecinDAO.findAll();
        Map<String, List<RendezVous>> existingDoctorAppointments = new HashMap<>();

        for (Medecin m : allDoctors) {
            if (!m.getMatricule().equals(doctorToDelete.getMatricule())) {
                existingDoctorAppointments.put(m.getMatricule(), rendezVousDAO.findByMedecin(m.getMatricule()));
            }
        }

        return calculateReassignment(doctorToDelete, doctorAppointments, allDoctors, existingDoctorAppointments);
    }

    /**
     * Pure algorithm to calculate reassignment plan given in-memory lists.
     */
    public ReassignmentPlan calculateReassignment(Medecin doctorToDelete,
                                                 List<RendezVous> appointmentsToReassign,
                                                 List<Medecin> allDoctors,
                                                 Map<String, List<RendezVous>> existingAppointments) {
        if (appointmentsToReassign == null || appointmentsToReassign.isEmpty()) {
            return new ReassignmentPlan(doctorToDelete, Collections.emptyList(), Collections.emptyList(), 0);
        }

        String targetSpecialty = doctorToDelete.getSpecialite() != null ? doctorToDelete.getSpecialite().trim() : "";

        // 1. Find candidate doctors with exact same specialty (excluding doctor to delete)
        List<Medecin> candidates = allDoctors.stream()
                .filter(m -> !m.getMatricule().equals(doctorToDelete.getMatricule()))
                .filter(m -> m.getSpecialite() != null && m.getSpecialite().trim().equalsIgnoreCase(targetSpecialty))
                .toList();

        int totalCount = appointmentsToReassign.size();

        if (candidates.isEmpty()) {
            List<UnassignedAppointment> unassignedList = new ArrayList<>();
            for (RendezVous rdv : appointmentsToReassign) {
                unassignedList.add(new UnassignedAppointment(
                        rdv,
                        "Aucun autre médecin avec la spécialité « " + targetSpecialty + " » n'est disponible."
                ));
            }
            return new ReassignmentPlan(doctorToDelete, Collections.emptyList(), unassignedList, totalCount);
        }

        // 2. Build schedules and daily workload counters for candidates
        Map<String, List<TimeSlot>> candidateSchedules = new HashMap<>();
        Map<String, Map<LocalDate, Integer>> candidateDailyWorkload = new HashMap<>();

        for (Medecin candidate : candidates) {
            String mat = candidate.getMatricule();
            candidateSchedules.put(mat, new ArrayList<>());
            candidateDailyWorkload.put(mat, new HashMap<>());

            List<RendezVous> existing = existingAppointments != null ? existingAppointments.get(mat) : null;
            if (existing != null) {
                for (RendezVous rdv : existing) {
                    // Do not block schedule for cancelled appointments
                    if (!"Annulé".equalsIgnoreCase(rdv.getStatut())) {
                        LocalDateTime start = rdv.getDateHeure();
                        LocalDateTime end = start.plus(DEFAULT_APPOINTMENT_DURATION);
                        candidateSchedules.get(mat).add(new TimeSlot(start, end));

                        LocalDate date = start.toLocalDate();
                        Map<LocalDate, Integer> daily = candidateDailyWorkload.get(mat);
                        daily.put(date, daily.getOrDefault(date, 0) + 1);
                    }
                }
            }
        }

        // Sort appointments by date & time for deterministic reassignment
        List<RendezVous> sortedAppointments = new ArrayList<>(appointmentsToReassign);
        sortedAppointments.sort(Comparator.comparing(RendezVous::getDateHeure));

        List<ReassignmentItem> assignments = new ArrayList<>();
        List<UnassignedAppointment> unassigned = new ArrayList<>();

        for (RendezVous rdv : sortedAppointments) {
            LocalDateTime newStart = rdv.getDateHeure();
            LocalDateTime newEnd = newStart.plus(DEFAULT_APPOINTMENT_DURATION);
            LocalDate rdvDate = newStart.toLocalDate();
            TimeSlot targetSlot = new TimeSlot(newStart, newEnd);

            // If appointment is already cancelled, it doesn't take time slot, but still assign to valid doctor
            boolean isCancelled = "Annulé".equalsIgnoreCase(rdv.getStatut());

            List<Medecin> availableCandidates = new ArrayList<>();
            for (Medecin candidate : candidates) {
                String mat = candidate.getMatricule();
                List<TimeSlot> slots = candidateSchedules.get(mat);

                boolean conflict = false;
                if (!isCancelled && slots != null) {
                    for (TimeSlot existingSlot : slots) {
                        if (targetSlot.overlapsWith(existingSlot)) {
                            conflict = true;
                            break;
                        }
                    }
                }

                if (!conflict) {
                    availableCandidates.add(candidate);
                }
            }

            if (availableCandidates.isEmpty()) {
                String dateStr = rdv.getDateHeure().format(DATE_FMT) + " à " + rdv.getDateHeure().format(TIME_FMT);
                unassigned.add(new UnassignedAppointment(
                        rdv,
                        "Conflit d'horaire le " + dateStr + " : tous les médecins de la spécialité sont occupés."
                ));
            } else {
                // Prioritize candidate with fewest appointments on that day
                availableCandidates.sort((d1, d2) -> {
                    int w1 = candidateDailyWorkload.get(d1.getMatricule()).getOrDefault(rdvDate, 0);
                    int w2 = candidateDailyWorkload.get(d2.getMatricule()).getOrDefault(rdvDate, 0);
                    if (w1 != w2) {
                        return Integer.compare(w1, w2);
                    }
                    int nameComp = d1.getNom().compareToIgnoreCase(d2.getNom());
                    if (nameComp != 0) return nameComp;
                    return d1.getMatricule().compareTo(d2.getMatricule());
                });

                Medecin chosenDoctor = availableCandidates.get(0);
                String chosenMat = chosenDoctor.getMatricule();

                assignments.add(new ReassignmentItem(rdv, chosenDoctor));

                // Add newly reassigned appointment to chosen doctor's schedule for subsequent checks!
                if (!isCancelled) {
                    candidateSchedules.get(chosenMat).add(targetSlot);
                    Map<LocalDate, Integer> daily = candidateDailyWorkload.get(chosenMat);
                    daily.put(rdvDate, daily.getOrDefault(rdvDate, 0) + 1);
                }
            }
        }

        return new ReassignmentPlan(doctorToDelete, assignments, unassigned, totalCount);
    }

    /**
     * Executes the atomic reassignment & doctor deletion in a single database transaction.
     * All-or-nothing: either all appointments are reassigned and doctor is deleted, or rolled back.
     */
    public void executeReassignment(ReassignmentPlan plan) throws SQLException {
        UserSession.getInstance().requireAdmin();
        if (!plan.isFullyReassignable()) {
            throw new IllegalStateException("Impossible d'exécuter la réassignation : des rendez-vous ne peuvent pas être réassignés.");
        }

        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                // 1. Reassign every appointment
                for (ReassignmentItem item : plan.getAssignments()) {
                    rendezVousDAO.updateDoctor(c, item.appointment().getId(), item.replacementDoctor().getMatricule());
                    auditService.record(c, "DOCTOR_REASSIGN", "APPOINTMENT",
                            Integer.toString(item.appointment().getId()),
                            "Médecin réaffecté de "
                                    + plan.getDoctorToDelete().getMatricule() + " à "
                                    + item.replacementDoctor().getMatricule());
                }

                // 2. Delete the original doctor
                medecinDAO.delete(c, plan.getDoctorToDelete().getMatricule());
                auditService.record(c, "DELETE", "DOCTOR",
                        plan.getDoctorToDelete().getMatricule(),
                        "Médecin supprimé après réaffectation des rendez-vous");

                // 3. Commit transaction
                c.commit();
            } catch (SQLException e) {
                try {
                    c.rollback();
                } catch (SQLException rollbackEx) {
                    e.addSuppressed(rollbackEx);
                }
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        }
    }
}
