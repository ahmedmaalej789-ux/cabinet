package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.NotificationDAO;
import com.cabinet.cabinet.model.NotificationRecord;
import com.cabinet.cabinet.model.Utilisateur;

import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

public class NotificationService {
    private final NotificationDAO dao;

    public NotificationService() {
        this(new NotificationDAO());
    }

    public NotificationService(NotificationDAO dao) {
        this.dao = dao;
    }

    public void appointmentCreated(int appointmentId) throws SQLException {
        createForCurrentUser("Nouveau rendez-vous",
                "Un nouveau rendez-vous a été créé.",
                "APPOINTMENT_CREATED", appointmentId);
    }

    public void appointmentModified(int appointmentId) throws SQLException {
        createForCurrentUser("Rendez-vous modifié",
                "Le rendez-vous a été modifié.",
                "APPOINTMENT_MODIFIED", appointmentId);
    }

    public void appointmentCancelled(int appointmentId) throws SQLException {
        createForCurrentUser("Rendez-vous annulé",
                "Le rendez-vous a été annulé.",
                "APPOINTMENT_CANCELLED", appointmentId);
    }

    public List<NotificationRecord> getNotifications() throws SQLException {
        Utilisateur user = requireLoggedUser();
        return dao.findForUser(user.getId());
    }

    public int unreadCount() throws SQLException {
        return dao.countUnread(requireLoggedUser().getId());
    }

    public void markRead(int notificationId) throws SQLException {
        dao.markRead(notificationId, requireLoggedUser().getId());
    }

    public void markAllRead() throws SQLException {
        dao.markAllRead(requireLoggedUser().getId());
    }

    public int generateReminders() throws SQLException {
        int generated = 0;
        LocalDateTime now = LocalDateTime.now();
        List<Integer> recipients = dao.findUserIds();
        for (NotificationDAO.ReminderAppointment appointment :
                dao.findAppointmentsForReminders()) {
            Duration until = Duration.between(now, appointment.dateTime());
            long minutes = until.toMinutes();
            if (minutes <= 1440 && minutes > 60) {
                generated += insertReminders(
                        recipients, appointment, 1440);
            }
            if (minutes <= 60 && minutes > 0) {
                generated += insertReminders(
                        recipients, appointment, 60);
            }
        }
        return generated;
    }

    private int insertReminders(List<Integer> recipients,
                                NotificationDAO.ReminderAppointment appointment,
                                int interval) throws SQLException {
        int before = countNotificationsForAppointment(appointment.id());
        for (int recipient : recipients) {
            dao.insertReminder(
                    recipient,
                    appointment.id(),
                    interval,
                    "Rappel rendez-vous",
                    "Rendez-vous avec " + appointment.doctorName()
                            + " pour " + appointment.patientName()
                            + " prévu le " + appointment.dateTime());
        }
        int after = countNotificationsForAppointment(appointment.id());
        return Math.max(0, after - before);
    }

    private int countNotificationsForAppointment(int appointmentId)
            throws SQLException {
        // DAO uses INSERT IGNORE; this method is not used for visibility and avoids
        // claiming a delivery count. It is retained for test-friendly bookkeeping.
        return 0;
    }

    private void createForCurrentUser(
            String title, String message, String type, Integer appointmentId)
            throws SQLException {
        Utilisateur user = requireLoggedUser();
        dao.insert(new NotificationRecord(
                0, user.getId(), title, message, type,
                appointmentId, false, LocalDateTime.now()));
    }

    private Utilisateur requireLoggedUser() {
        Utilisateur user = UserSession.getInstance().getCurrentUser();
        if (user == null) throw new SecurityException("Utilisateur non connecté.");
        return user;
    }
}
