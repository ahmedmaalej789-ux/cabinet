package com.cabinet.cabinet.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {
    private static final String URL =
            "jdbc:mysql://localhost:3306/cabinet_medical?useUnicode=true&characterEncoding=UTF-8";
    private static final String USER = "root";
    private static final String PASSWORD = "";   // XAMPP default is empty

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    // Quick test: run this class on its own
    public static void main(String[] args) {
        try (Connection c = getConnection()) {
            System.out.println("Connected: " + c.getCatalog());
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}