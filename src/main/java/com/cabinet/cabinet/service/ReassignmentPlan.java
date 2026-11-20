package com.cabinet.cabinet.service;

import com.cabinet.cabinet.model.Medecin;

import java.util.Collections;
import java.util.List;

public class ReassignmentPlan {
    private final Medecin doctorToDelete;
    private final List<ReassignmentItem> assignments;
    private final List<UnassignedAppointment> unassignedAppointments;
    private final int totalAppointmentsCount;

    public ReassignmentPlan(Medecin doctorToDelete,
                            List<ReassignmentItem> assignments,
                            List<UnassignedAppointment> unassignedAppointments,
                            int totalAppointmentsCount) {
        this.doctorToDelete = doctorToDelete;
        this.assignments = assignments != null ? List.copyOf(assignments) : Collections.emptyList();
        this.unassignedAppointments = unassignedAppointments != null ? List.copyOf(unassignedAppointments) : Collections.emptyList();
        this.totalAppointmentsCount = totalAppointmentsCount;
    }

    public Medecin getDoctorToDelete() {
        return doctorToDelete;
    }

    public List<ReassignmentItem> getAssignments() {
        return assignments;
    }

    public List<UnassignedAppointment> getUnassignedAppointments() {
        return unassignedAppointments;
    }

    public int getTotalAppointmentsCount() {
        return totalAppointmentsCount;
    }

    public boolean hasNoAppointments() {
        return totalAppointmentsCount == 0;
    }

    public boolean isFullyReassignable() {
        return unassignedAppointments.isEmpty() && (totalAppointmentsCount == 0 || assignments.size() == totalAppointmentsCount);
    }
}
