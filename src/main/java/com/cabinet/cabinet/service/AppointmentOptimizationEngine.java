package com.cabinet.cabinet.service;

import com.cabinet.cabinet.model.AppointmentRecommendation;
import com.cabinet.cabinet.model.DoctorSchedulePeriod;
import com.cabinet.cabinet.model.DoctorUnavailability;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.RendezVous;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AppointmentOptimizationEngine {
    private static final int MAX_RECOMMENDATIONS = 12;

    private record Visit(int id, String doctorId, LocalDateTime start, String status) {}

    public List<AppointmentRecommendation> analyze(
            List<RendezVous> appointments,
            List<Medecin> doctors,
            Map<String, List<DoctorSchedulePeriod>> periodsByDoctor,
            Map<String, List<DoctorUnavailability>> unavailabilityByDoctorDate,
            LocalDate from,
            LocalDate to,
            LocalDateTime now) {
        if (appointments == null || doctors == null || from == null || to == null
                || now == null || to.isBefore(from)) {
            throw new IllegalArgumentException("Période ou données d'optimisation invalides.");
        }

        Map<String, Medecin> doctorById = new HashMap<>();
        doctors.forEach(doctor -> doctorById.put(doctor.getMatricule(), doctor));
        List<Visit> visits = new ArrayList<>();
        for (RendezVous appointment : appointments) {
            if ("Planifié".equals(appointment.getStatut())
                    && appointment.getDateHeure().isAfter(now)
                    && doctorById.containsKey(appointment.getMatriculeMedecin())) {
                visits.add(new Visit(appointment.getId(), appointment.getMatriculeMedecin(),
                        appointment.getDateHeure(), appointment.getStatut()));
            }
        }

        Map<String, Integer> dayLoads = new HashMap<>();
        for (Visit visit : visits) increment(dayLoads, visit.doctorId(), visit.start().toLocalDate(), 1);
        List<AppointmentRecommendation> recommendations = new ArrayList<>();
        Set<Integer> recommendedIds = new HashSet<>();

        while (recommendations.size() < MAX_RECOMMENDATIONS) {
            Candidate candidate = findCandidate(
                    visits, doctors, periodsByDoctor, unavailabilityByDoctorDate,
                    from, to, now, dayLoads, recommendedIds);
            if (candidate == null) break;

            Medecin doctor = doctorById.get(candidate.visit().doctorId());
            String reason = "Rééquilibrage proposé : Dr. " + doctor.getPrenom() + " "
                    + doctor.getNom() + " a " + candidate.sourceLoad()
                    + " rendez-vous le " + candidate.visit().start().toLocalDate()
                    + ", contre " + candidate.targetLoad() + " le "
                    + candidate.proposed().toLocalDate() + ".";
            recommendations.add(new AppointmentRecommendation(
                    candidate.visit().id(),
                    findPatientName(appointments, candidate.visit().id()),
                    doctor.getMatricule(),
                    "Dr. " + doctor.getPrenom() + " " + doctor.getNom(),
                    doctor.getSpecialite(),
                    candidate.visit().start(),
                    candidate.proposed(),
                    reason,
                    2));

            recommendedIds.add(candidate.visit().id());
            increment(dayLoads, doctor.getMatricule(), candidate.visit().start().toLocalDate(), -1);
            increment(dayLoads, doctor.getMatricule(), candidate.proposed().toLocalDate(), 1);
            visits.set(visits.indexOf(candidate.visit()),
                    new Visit(candidate.visit().id(), candidate.visit().doctorId(),
                            candidate.proposed(), candidate.visit().status()));
        }
        return List.copyOf(recommendations);
    }

    private record Candidate(
            Visit visit, LocalDateTime proposed, int sourceLoad, int targetLoad) {}

    private Candidate findCandidate(
            List<Visit> visits,
            List<Medecin> doctors,
            Map<String, List<DoctorSchedulePeriod>> periodsByDoctor,
            Map<String, List<DoctorUnavailability>> unavailabilityByDoctorDate,
            LocalDate from,
            LocalDate to,
            LocalDateTime now,
            Map<String, Integer> dayLoads,
            Set<Integer> recommendedIds) {
        Candidate best = null;
        int bestGap = 1;
        for (Medecin doctor : doctors) {
            List<LocalDate> dates = from.datesUntil(to.plusDays(1)).toList();
            if (dates.size() < 2) continue;
            List<LocalDate> sourceDates = dates.stream()
                    .sorted(Comparator.comparingInt(
                            (LocalDate day) -> load(dayLoads, doctor.getMatricule(), day))
                            .reversed())
                    .toList();
            for (LocalDate sourceDate : sourceDates) {
                int sourceLoad = load(dayLoads, doctor.getMatricule(), sourceDate);
                if (sourceLoad < 2) break;
                for (LocalDate targetDate : dates) {
                    if (targetDate.equals(sourceDate)) continue;
                    int targetLoad = load(dayLoads, doctor.getMatricule(), targetDate);
                    if (sourceLoad - targetLoad <= bestGap) continue;

                    List<Visit> sourceAppointments = visits.stream()
                            .filter(visit -> visit.doctorId().equals(doctor.getMatricule()))
                            .filter(visit -> visit.start().toLocalDate().equals(sourceDate))
                            .filter(visit -> visit.start().isAfter(now))
                            .filter(visit -> !recommendedIds.contains(visit.id()))
                            .sorted(Comparator.comparing(Visit::start).reversed())
                            .toList();
                    for (Visit visit : sourceAppointments) {
                        LocalDateTime proposed = findAvailableSlot(
                                doctor.getMatricule(), targetDate, visit.start().toLocalTime(),
                                visits, periodsByDoctor, unavailabilityByDoctorDate, now);
                        if (proposed == null) continue;
                        int gap = sourceLoad - targetLoad;
                        if (gap > bestGap) {
                            best = new Candidate(visit, proposed, sourceLoad, targetLoad);
                            bestGap = gap;
                        }
                        break;
                    }
                }
            }
        }
        return best;
    }

    private LocalDateTime findAvailableSlot(
            String doctorId,
            LocalDate date,
            LocalTime preferredTime,
            List<Visit> visits,
            Map<String, List<DoctorSchedulePeriod>> periodsByDoctor,
            Map<String, List<DoctorUnavailability>> unavailabilityByDoctorDate,
            LocalDateTime now) {
        List<DoctorSchedulePeriod> periods =
                periodsByDoctor.getOrDefault(doctorId, List.of());
        List<DoctorSchedulePeriod> dailyPeriods = periods.stream()
                .filter(period -> period.dayOfWeek() == date.getDayOfWeek().getValue())
                .toList();
        List<DoctorSchedulePeriod> workPeriods = periods.stream()
                .filter(period -> period.dayOfWeek() == date.getDayOfWeek().getValue())
                .filter(period -> period.periodType() == DoctorSchedulePeriod.PeriodType.WORK)
                .toList();
        List<LocalTime> possibleTimes = new ArrayList<>();
        if (workPeriods.isEmpty()) {
            for (int halfHour = 0; halfHour < 47; halfHour++) {
                possibleTimes.add(LocalTime.MIDNIGHT.plusMinutes(halfHour * 30L));
            }
        } else if (!workPeriods.isEmpty()) {
            for (int halfHour = 0; halfHour < 47; halfHour++) {
                LocalTime time = LocalTime.MIDNIGHT.plusMinutes(halfHour * 30L);
                boolean insideWorkingPeriod = workPeriods.stream().anyMatch(work ->
                        !time.isBefore(work.startTime())
                                && !time.plusMinutes(30).isAfter(work.endTime()));
                if (insideWorkingPeriod) {
                    possibleTimes.add(time);
                }
            }
        }

        return possibleTimes.stream()
                .distinct()
                .sorted(Comparator.comparingLong(time ->
                        Math.abs(java.time.Duration.between(preferredTime, time).toMinutes())))
                .map(date::atTime)
                .filter(candidate -> candidate.isAfter(now))
                .filter(candidate -> isAvailable(
                        doctorId, candidate, dailyPeriods,
                        unavailabilityByDoctorDate, visits))
                .findFirst()
                .orElse(null);
    }

    private boolean isAvailable(
            String doctorId,
            LocalDateTime candidate,
            List<DoctorSchedulePeriod> periods,
            Map<String, List<DoctorUnavailability>> unavailabilityByDoctorDate,
            List<Visit> visits) {
        LocalTime start = candidate.toLocalTime();
        LocalTime end = start.plusMinutes(30);
        if (periods.stream()
                .filter(period -> period.periodType() == DoctorSchedulePeriod.PeriodType.BREAK)
                .anyMatch(period -> period.overlaps(start, end))) {
            return false;
        }
        List<DoctorUnavailability> unavailable = unavailabilityByDoctorDate
                .getOrDefault(unavailabilityKey(doctorId, candidate.toLocalDate()), List.of());
        if (unavailable.stream().anyMatch(period -> period.overlaps(start, end))) {
            return false;
        }
        LocalDateTime endDateTime = candidate.plusMinutes(30);
        return visits.stream()
                .filter(visit -> visit.doctorId().equals(doctorId))
                .filter(visit -> "Planifié".equals(visit.status()))
                .noneMatch(visit -> visit.start().isBefore(endDateTime)
                        && visit.start().plusMinutes(30).isAfter(candidate));
    }

    public static String unavailabilityKey(String doctorId, LocalDate date) {
        return doctorId + "|" + date;
    }

    private static int load(Map<String, Integer> loads, String doctorId, LocalDate date) {
        return loads.getOrDefault(key(doctorId, date), 0);
    }

    private static void increment(
            Map<String, Integer> loads, String doctorId, LocalDate date, int amount) {
        loads.merge(key(doctorId, date), amount, Integer::sum);
    }

    private static String key(String doctorId, LocalDate date) {
        return doctorId + "|" + date;
    }

    private String findPatientName(List<RendezVous> appointments, int id) {
        return appointments.stream()
                .filter(appointment -> appointment.getId() == id)
                .map(RendezVous::getPatientNom)
                .findFirst().orElse("");
    }
}
