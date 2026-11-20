package com.cabinet.cabinet.migration;

import java.sql.Connection;
import java.sql.SQLException;

public interface Migration {
    String version();

    String description();

    String checksum();

    void apply(Connection connection) throws SQLException;
}
