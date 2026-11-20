package com.cabinet.cabinet.service;

import com.cabinet.cabinet.model.Medecin;
import com.cabinet.cabinet.model.RendezVous;

public record ReassignmentItem(RendezVous appointment, Medecin replacementDoctor) {
}
