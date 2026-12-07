package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.AccueilDAO;
import com.cabinet.cabinet.model.AccueilOverview;
import com.cabinet.cabinet.model.Utilisateur;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class AccueilService {
    private final AccueilDAO accueilDao;
    private final NotificationService notificationService;

    public AccueilService() {
        this(new AccueilDAO(), new NotificationService());
    }

    public AccueilService(AccueilDAO accueilDao, NotificationService notificationService) {
        this.accueilDao = accueilDao;
        this.notificationService = notificationService;
    }

    public AccueilOverview loadOverview() throws SQLException {
        UserSession session = UserSession.getInstance();
        Utilisateur user = session.getCurrentUser();
        if (user == null || (!session.isAdmin() && !session.isSecretary())) {
            throw new SecurityException("Action non autorisée.");
        }
        int unread = notificationService.unreadCount();
        return accueilDao.load(LocalDate.now(), LocalDateTime.now(), unread, session.isAdmin());
    }
}
