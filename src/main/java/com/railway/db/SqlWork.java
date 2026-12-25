package com.railway.db;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * A unit of database work that runs on a connection supplied by
 * {@link TransactionManager}.
 *
 * @param <T> result of the work
 */
@FunctionalInterface
public interface SqlWork<T> {

    T execute(Connection connection) throws SQLException;
}
