package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.DoctorAnalyticsDAO;
import com.cabinet.cabinet.dao.MedecinDAO;
import com.cabinet.cabinet.model.DoctorAnalyticsSnapshot;
import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.DoctorPerformance;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DoctorAnalyticsService {
    private record Interval(int start, int end) {}

    private final DoctorAnalyticsDAO dao;
    private final MedecinDAO medecinDAO;

    public DoctorAnalyticsService() {
        this(new DoctorAnalyticsDAO(), new MedecinDAO());
    }

    public DoctorAnalyticsService(DoctorAnalyticsDAO dao) {
        this(dao, new MedecinDAO());
    }

    public DoctorAnalyticsService(DoctorAnalyticsDAO dao, MedecinDAO medecinDAO) {
        this.dao = dao;
        this.medecinDAO = medecinDAO;
    }

    public List<Medecin> listDoctors() throws SQLException {
        UserSession.getInstance().requireAdmin();
        return medecinDAO.findAll();
    }

    public DoctorAnalyticsSnapshot load(
            LocalDate from, LocalDate to, String doctorId, String specialty)
            throws SQLException {
        UserSession.getInstance().requireAdmin();
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Choisissez une période valide.");
        }
        if (from.plusYears(5).isBefore(to)) {
            throw new IllegalArgumentException(
                    "La période ne peut pas dépasser cinq ans.");
        }

        List<DoctorPerformance> performance =
                dao.doctorPerformance(from, to, doctorId, specialty);
        Map<String, List<DoctorAnalyticsDAO.ScheduleBlock>> schedules = new HashMap<>();
        for (DoctorAnalyticsDAO.ScheduleBlock block :
                dao.scheduleBlocks(doctorId, specialty)) {
            schedules.computeIfAbsent(block.doctorId(), ignored -> new ArrayList<>())
                    .add(block);
        }
        Map<String, Map<LocalDate, List<Interval>>> unavailability =
                new HashMap<>();
        for (DoctorAnalyticsDAO.UnavailableBlock block :
                dao.unavailability(from, to, doctorId, specialty)) {
            unavailability.computeIfAbsent(block.doctorId(), ignored -> new HashMap<>())
                    .computeIfAbsent(block.date(), ignored -> new ArrayList<>())
                    .add(interval(block.start(), block.end()));
        }
        List<DoctorPerformance> withUtilization = performance.stream()
                .map(doctor -> withUtilization(doctor, from, to,
                        schedules.get(doctor.doctorId()),
                        unavailability.getOrDefault(doctor.doctorId(), Map.of())))
                .toList();

        return new DoctorAnalyticsSnapshot(withUtilization,
                dao.appointmentsBySpecialty(from, to, doctorId, specialty),
                dao.appointmentsByStatus(from, to, doctorId, specialty),
                fillMonths(from, to,
                        dao.appointmentsByMonth(from, to, doctorId, specialty)),
                fillMonths(from, to,
                        dao.patientRegistrationsByMonth(from, to)));
    }

    private DoctorPerformance withUtilization(
            DoctorPerformance doctor, LocalDate from, LocalDate to,
            List<DoctorAnalyticsDAO.ScheduleBlock> blocks,
            Map<LocalDate, List<Interval>> unavailable) {
        if (blocks == null || blocks.isEmpty()) return doctor;
        Map<Integer, List<Interval>> workByDay = new HashMap<>();
        Map<Integer, List<Interval>> breaksByDay = new HashMap<>();
        for (DoctorAnalyticsDAO.ScheduleBlock block : blocks) {
            Map<Integer, List<Interval>> target =
                    "WORK".equals(block.type()) ? workByDay : breaksByDay;
            target.computeIfAbsent(block.dayOfWeek(), ignored -> new ArrayList<>())
                    .add(interval(block.start(), block.end()));
        }
        long availableMinutes = 0;
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            int weekday = day.getDayOfWeek().getValue();
            List<Interval> work = merge(workByDay.getOrDefault(weekday, List.of()));
            if (work.isEmpty()) continue;
            availableMinutes += work.stream().mapToLong(i -> i.end() - i.start()).sum();

            List<Interval> excluded = new ArrayList<>(
                    breaksByDay.getOrDefault(weekday, List.of()));
            excluded.addAll(unavailable.getOrDefault(day, List.of()));
            List<Interval> clipped = new ArrayList<>();
            for (Interval workInterval : work) {
                for (Interval blocked : excluded) {
                    int start = Math.max(workInterval.start(), blocked.start());
                    int end = Math.min(workInterval.end(), blocked.end());
                    if (start < end) clipped.add(new Interval(start, end));
                }
            }
            availableMinutes -= merge(clipped).stream()
                    .mapToLong(i -> i.end() - i.start()).sum();
        }
        if (availableMinutes <= 0) return doctor;
        long appointmentMinutes = Math.max(0,
                doctor.totalAppointments() - doctor.cancelledAppointments()) * 30;
        double utilization = appointmentMinutes * 100.0 / availableMinutes;
        return new DoctorPerformance(doctor.doctorId(), doctor.doctorName(),
                doctor.specialty(), doctor.totalAppointments(),
                doctor.completedAppointments(), doctor.cancelledAppointments(),
                doctor.pendingAppointments(), doctor.completionRate(),
                doctor.cancellationRate(), doctor.consultationCount(), utilization);
    }

    private Interval interval(java.time.LocalTime start, java.time.LocalTime end) {
        return new Interval(start.getHour() * 60 + start.getMinute(),
                end.getHour() * 60 + end.getMinute());
    }

    private List<Interval> merge(List<Interval> source) {
        if (source.isEmpty()) return List.of();
        List<Interval> sorted = source.stream()
                .filter(interval -> interval.end() > interval.start())
                .sorted(Comparator.comparingInt(Interval::start)).toList();
        if (sorted.isEmpty()) return List.of();
        List<Interval> merged = new ArrayList<>();
        int start = sorted.get(0).start();
        int end = sorted.get(0).end();
        for (int i = 1; i < sorted.size(); i++) {
            Interval current = sorted.get(i);
            if (current.start() <= end) {
                end = Math.max(end, current.end());
            } else {
                merged.add(new Interval(start, end));
                start = current.start();
                end = current.end();
            }
        }
        merged.add(new Interval(start, end));
        return merged;
    }

    private Map<String, Long> fillMonths(
            LocalDate from, LocalDate to, Map<String, Long> results) {
        Map<String, Long> filled = new LinkedHashMap<>();
        for (YearMonth month = YearMonth.from(from);
             !month.isAfter(YearMonth.from(to)); month = month.plusMonths(1)) {
            String key = month.toString();
            filled.put(key, results.getOrDefault(key, 0L));
        }
        return filled;
    }
}
