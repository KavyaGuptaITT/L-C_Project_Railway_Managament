package com.railway.db;

import java.sql.Connection;
import java.sql.SQLException;

/** A unit of database work with no result, run by {@link TransactionManager#runInTransaction}. */
@FunctionalInterface
public interface SqlAction {

    void execute(Connection connection) throws SQLException;
}
