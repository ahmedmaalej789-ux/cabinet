package com.cabinet.cabinet.dao;

import com.cabinet.cabinet.model.DoctorSchedulePeriod;
import com.cabinet.cabinet.model.DoctorUnavailability;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class DoctorScheduleDAO {
    public List<DoctorSchedulePeriod> findPeriods(String matricule) throws SQLException {
        String sql = "SELECT * FROM doctor_schedule_period "
                + "WHERE matricule_medecin = ? ORDER BY day_of_week, start_time";
        return queryPeriods(sql, matricule, 0);
    }

    public List<DoctorSchedulePeriod> findPeriods(String matricule, int dayOfWeek)
            throws SQLException {
        String sql = "SELECT * FROM doctor_schedule_period "
                + "WHERE matricule_medecin = ? AND day_of_week = ? "
                + "ORDER BY start_time";
        return queryPeriods(sql, matricule, dayOfWeek);
    }

    private List<DoctorSchedulePeriod> queryPeriods(
            String sql, String matricule, int dayOfWeek) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            return queryPeriods(c, sql, matricule, dayOfWeek);
        }
    }

    public List<DoctorSchedulePeriod> findPeriods(
            Connection connection, String matricule, int dayOfWeek) throws SQLException {
        String sql = "SELECT * FROM doctor_schedule_period "
                + "WHERE matricule_medecin = ? AND day_of_week = ? "
                + "ORDER BY start_time";
        return queryPeriods(connection, sql, matricule, dayOfWeek);
    }

    private List<DoctorSchedulePeriod> queryPeriods(
            Connection connection, String sql, String matricule, int dayOfWeek)
            throws SQLException {
        List<DoctorSchedulePeriod> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, matricule);
            if (dayOfWeek > 0) ps.setInt(2, dayOfWeek);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new DoctorSchedulePeriod(
                            rs.getInt("id"),
                            rs.getString("matricule_medecin"),
                            rs.getInt("day_of_week"),
                            rs.getTime("start_time").toLocalTime(),
                            rs.getTime("end_time").toLocalTime(),
                            DoctorSchedulePeriod.PeriodType.valueOf(rs.getString("period_type"))));
                }
            }
        }
        return result;
    }

    public void insertPeriod(DoctorSchedulePeriod period) throws SQLException {
        String sql = "INSERT INTO doctor_schedule_period "
                + "(matricule_medecin, day_of_week, start_time, end_time, period_type) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, period.matriculeMedecin());
            ps.setInt(2, period.dayOfWeek());
            ps.setTime(3, Time.valueOf(period.startTime()));
            ps.setTime(4, Time.valueOf(period.endTime()));
            ps.setString(5, period.periodType().name());
            ps.executeUpdate();
        }
    }

    public void deletePeriod(int id) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "DELETE FROM doctor_schedule_period WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    public List<DoctorUnavailability> findUnavailability(
            String matricule, LocalDate date) throws SQLException {
        String sql = "SELECT * FROM doctor_unavailability "
                + "WHERE matricule_medecin = ? AND unavailable_date = ? "
                + "ORDER BY start_time";
        try (Connection c = DBConnection.getConnection()) {
            return findUnavailability(c, sql, matricule, date);
        }
    }

    public List<DoctorUnavailability> findUnavailability(
            Connection connection, String matricule, LocalDate date) throws SQLException {
        String sql = "SELECT * FROM doctor_unavailability "
                + "WHERE matricule_medecin = ? AND unavailable_date = ? "
                + "ORDER BY start_time";
        return findUnavailability(connection, sql, matricule, date);
    }

    private List<DoctorUnavailability> findUnavailability(
            Connection connection, String sql, String matricule, LocalDate date)
            throws SQLException {
        List<DoctorUnavailability> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, matricule);
            ps.setDate(2, Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new DoctorUnavailability(
                            rs.getInt("id"),
                            rs.getString("matricule_medecin"),
                            rs.getDate("unavailable_date").toLocalDate(),
                            rs.getTime("start_time").toLocalTime(),
                            rs.getTime("end_time").toLocalTime(),
                            DoctorUnavailability.Kind.valueOf(rs.getString("kind")),
                            rs.getString("reason")));
                }
            }
        }
        return result;
    }

    public List<DoctorUnavailability> findUnavailability(String matricule)
            throws SQLException {
        String sql = "SELECT * FROM doctor_unavailability "
                + "WHERE matricule_medecin = ? "
                + "ORDER BY unavailable_date DESC, start_time";
        List<DoctorUnavailability> result = new ArrayList<>();
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, matricule);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new DoctorUnavailability(
                            rs.getInt("id"),
                            rs.getString("matricule_medecin"),
                            rs.getDate("unavailable_date").toLocalDate(),
                            rs.getTime("start_time").toLocalTime(),
                            rs.getTime("end_time").toLocalTime(),
                            DoctorUnavailability.Kind.valueOf(rs.getString("kind")),
                            rs.getString("reason")));
                }
            }
        }
        return result;
    }

    public void insertUnavailability(DoctorUnavailability unavailable) throws SQLException {
        String sql = "INSERT INTO doctor_unavailability "
                + "(matricule_medecin, unavailable_date, start_time, end_time, kind, reason) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, unavailable.matriculeMedecin());
            ps.setDate(2, Date.valueOf(unavailable.date()));
            ps.setTime(3, Time.valueOf(unavailable.startTime()));
            ps.setTime(4, Time.valueOf(unavailable.endTime()));
            ps.setString(5, unavailable.kind().name());
            ps.setString(6, unavailable.reason());
            ps.executeUpdate();
        }
    }

    public void deleteUnavailability(int id) throws SQLException {
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "DELETE FROM doctor_unavailability WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }
}
