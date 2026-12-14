package com.inspien.eai.repository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Opens JDBC connections to one database. The shop DB (ORDER_TB) and the carrier DB
 * (SHIPMENT_TB) get separate instances because they are separate systems, even though
 * the assignment hosts both on the same server.
 */
public class Database {

    private final String url;
    private final String user;
    private final String password;

    public Database(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    // ponytail: new connection per call, add a pool (e.g. HikariCP) if request volume grows
    public Connection open() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }
}
