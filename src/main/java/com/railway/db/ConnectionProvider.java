package com.railway.db;

import java.sql.Connection;

/**
 * Source of JDBC connections. Services never call DriverManager directly,
 * so the way connections are created can change in one place.
 */
public interface ConnectionProvider {

    /** Opens a new connection; the caller must close it. */
    Connection openConnection();
}
