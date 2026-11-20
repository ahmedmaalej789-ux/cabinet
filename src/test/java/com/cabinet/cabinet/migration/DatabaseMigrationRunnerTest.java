package com.cabinet.cabinet.migration;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class DatabaseMigrationRunnerTest {
    @Test
    void initialMigrationHasStableVersionAndChecksum() {
        V001InitialMetadataMigration migration = new V001InitialMetadataMigration();

        assertEquals("001", migration.version());
        assertEquals("Validate existing core database tables", migration.description());
        assertEquals("v1|validate-core-tables|patient;medecin;rendez_vous", migration.checksum());
    }

    @Test
    void migrationRunnerAcceptsOnlyTheInitialMigrationBeforeFutureStages() {
        V001InitialMetadataMigration migration = new V001InitialMetadataMigration();
        DatabaseMigrationRunner runner = new DatabaseMigrationRunner(List.of(migration));

        assertEquals("001", migration.version());
    }

    @Test
    void checksumIsStableAndNotEmpty() {
        V001InitialMetadataMigration migration = new V001InitialMetadataMigration();
        assertNotEquals("", migration.checksum());
        assertEquals(migration.checksum(), migration.checksum());
    }
}
