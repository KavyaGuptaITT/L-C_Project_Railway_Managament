package com.railway.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Application locks (sp_getapplock) owned by the current transaction. They serialise
 * waiting-list numbering per (schedule, class) without locking whole tables.
 */
public class LockDao {

    private static final int LOCK_TIMEOUT_MILLIS = 10_000;

    /** Returns true if the lock was granted; it is released automatically at commit or rollback. */
    public boolean acquireWaitlistLock(Connection connection, int scheduleId, int travelClassId) throws SQLException {
        String sql = """
                SET NOCOUNT ON;
                DECLARE @result INT;
                EXEC @result = sp_getapplock @Resource = ?, @LockMode = 'Exclusive',
                                             @LockOwner = 'Transaction', @LockTimeout = ?;
                SELECT @result;""";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, "railway-waitlist-" + scheduleId + "-" + travelClassId);
            ps.setInt(2, LOCK_TIMEOUT_MILLIS);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) >= 0;
            }
        }
    }
}
