package com.cabinet.cabinet.service;

import com.cabinet.cabinet.model.RendezVous;

public record UnassignedAppointment(RendezVous appointment, String reason) {
}
