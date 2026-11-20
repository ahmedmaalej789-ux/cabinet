package com.cabinet.cabinet.migration;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class V002DoctorSchedulesMigration implements Migration {
    private static final String CHECKSUM =
            "v2|doctor-schedules|doctor_schedule_period;doctor_unavailability";

    @Override
    public String version() {
        return "002";
    }

    @Override
    public String description() {
        return "Add doctor schedules and dated unavailability";
    }

    @Override
    public String checksum() {
        return CHECKSUM;
    }

    @Override
    public void apply(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS doctor_schedule_period ("
                            + "id INT AUTO_INCREMENT PRIMARY KEY, "
                            + "matricule_medecin VARCHAR(20) NOT NULL, "
                            + "day_of_week TINYINT NOT NULL, "
                            + "start_time TIME NOT NULL, "
                            + "end_time TIME NOT NULL, "
                            + "period_type VARCHAR(10) NOT NULL DEFAULT 'WORK', "
                            + "CONSTRAINT fk_schedule_doctor FOREIGN KEY (matricule_medecin) "
                            + "REFERENCES medecin(matricule) ON UPDATE CASCADE ON DELETE CASCADE, "
                            + "CONSTRAINT chk_schedule_day CHECK (day_of_week BETWEEN 1 AND 7), "
                            + "CONSTRAINT chk_schedule_type CHECK (period_type IN ('WORK','BREAK')), "
                            + "CONSTRAINT chk_schedule_times CHECK (start_time < end_time), "
                            + "UNIQUE KEY uq_schedule_period "
                            + "(matricule_medecin, day_of_week, period_type, start_time, end_time)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");

            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS doctor_unavailability ("
                            + "id INT AUTO_INCREMENT PRIMARY KEY, "
                            + "matricule_medecin VARCHAR(20) NOT NULL, "
                            + "unavailable_date DATE NOT NULL, "
                            + "start_time TIME NOT NULL, "
                            + "end_time TIME NOT NULL, "
                            + "kind VARCHAR(20) NOT NULL DEFAULT 'TEMPORARY', "
                            + "reason VARCHAR(255), "
                            + "CONSTRAINT fk_unavailable_doctor FOREIGN KEY (matricule_medecin) "
                            + "REFERENCES medecin(matricule) ON UPDATE CASCADE ON DELETE CASCADE, "
                            + "CONSTRAINT chk_unavailability_kind "
                            + "CHECK (kind IN ('HOLIDAY','DAY_OFF','TEMPORARY','BREAK')), "
                            + "CONSTRAINT chk_unavailability_times CHECK (start_time < end_time), "
                            + "UNIQUE KEY uq_unavailability "
                            + "(matricule_medecin, unavailable_date, start_time, end_time)"
                            + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        }
    }
}
