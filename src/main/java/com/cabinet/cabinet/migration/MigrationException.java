package com.cabinet.cabinet.migration;

import java.sql.SQLException;

public class MigrationException extends RuntimeException {
    public MigrationException(String message) {
        super(message);
    }

    public MigrationException(String message, SQLException cause) {
        super(message, cause);
    }
}
