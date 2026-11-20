package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.AnalyticsDAO;
import com.cabinet.cabinet.model.DashboardStats;

import java.sql.SQLException;
import java.time.LocalDate;

public class DashboardAnalyticsService {
    private final AnalyticsDAO dao;

    public DashboardAnalyticsService() {
        this(new AnalyticsDAO());
    }

    public DashboardAnalyticsService(AnalyticsDAO dao) {
        this.dao = dao;
    }

    public DashboardStats getStats(LocalDate from, LocalDate to) throws SQLException {
        UserSession session = UserSession.getInstance();
        if (!session.isAdmin() && !session.isSecretary()) {
            throw new SecurityException("Action non autorisee.");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Periode invalide.");
        }
        return dao.getDashboard(from, to);
    }
}
