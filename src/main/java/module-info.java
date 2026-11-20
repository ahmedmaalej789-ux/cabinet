module com.cabinet.cabinet {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires mysql.connector.j;
    requires java.prefs;
    requires java.desktop;

    opens com.cabinet.cabinet to javafx.fxml;
    exports com.cabinet.cabinet;
    exports com.cabinet.cabinet.dao;
    exports com.cabinet.cabinet.model;
    exports com.cabinet.cabinet.service;
    exports com.cabinet.cabinet.migration;
}
