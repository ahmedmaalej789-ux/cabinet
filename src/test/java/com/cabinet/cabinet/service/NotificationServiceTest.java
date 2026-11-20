package com.cabinet.cabinet.service;

import com.cabinet.cabinet.dao.NotificationDAO;
import com.cabinet.cabinet.model.Role;
import com.cabinet.cabinet.model.Utilisateur;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NotificationServiceTest {
    private CapturingNotificationDAO dao;
    private NotificationService service;

    @BeforeEach
    void setUp() {
        dao = new CapturingNotificationDAO();
        service = new NotificationService(dao);
        UserSession.getInstance().logout();
    }

    @Test
    void creationAndModificationRequireLoggedUser() {
        assertThrows(SecurityException.class,
                () -> service.appointmentCreated(10));
        assertThrows(SecurityException.class,
                () -> service.appointmentModified(10));
    }

    @Test
    void creationNotificationUsesCurrentUserAndAppointment() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(2, "secretary", "Secretary", Role.SECRETARY));

        service.appointmentCreated(10);

        assertEquals(1, dao.records.size());
        assertEquals(10, dao.records.get(0).relatedAppointmentId());
        assertEquals("APPOINTMENT_CREATED", dao.records.get(0).type());
    }

    @Test
    void cancellationNotificationUsesCurrentUser() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(1, "admin", "Admin", Role.ADMIN));

        service.appointmentCancelled(12);

        assertEquals("APPOINTMENT_CANCELLED", dao.records.get(0).type());
    }

    @Test
    void reminderRecipientsAreUserSpecific() throws SQLException {
        UserSession.getInstance().login(
                new Utilisateur(2, "secretary", "Secretary", Role.SECRETARY));

        service.markRead(5);
        service.markAllRead();

        assertEquals(5, dao.markedId);
        assertEquals(2, dao.markedUserId);
        assertEquals(2, dao.markedAllUserId);
    }

    private static class CapturingNotificationDAO extends NotificationDAO {
        final List<com.cabinet.cabinet.model.NotificationRecord> records =
                new ArrayList<>();
        int markedId;
        int markedUserId;
        int markedAllUserId;

        @Override
        public void insert(com.cabinet.cabinet.model.NotificationRecord record) {
            records.add(record);
        }

        @Override
        public void markRead(int notificationId, int recipientUserId) {
            markedId = notificationId;
            markedUserId = recipientUserId;
        }

        @Override
        public void markAllRead(int recipientUserId) {
            markedAllUserId = recipientUserId;
        }

        @Override
        public List<Integer> findUserIds() {
            return List.of(1, 2);
        }

        @Override
        public List<ReminderAppointment> findAppointmentsForReminders() {
            return List.of();
        }
    }
}
