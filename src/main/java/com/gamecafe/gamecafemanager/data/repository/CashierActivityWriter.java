package com.gamecafe.gamecafemanager.data.repository;

import com.gamecafe.gamecafemanager.domain.model.OperationActor;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;

/** Writes activity on the same connection as the business transaction. */
final class CashierActivityWriter {
    private CashierActivityWriter() { }

    static void record(Connection connection, OperationActor actor, Instant time,
            String operation, long referenceId, String details) throws SQLException {
        if (actor == null) { return; }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO cashier_activity(user_id,user_name,shift_id,event_time,"
                        + "operation,reference_id,details) VALUES(?,?,?,?,?,?,?)")) {
            insert.setLong(1, actor.getUserId());
            insert.setString(2, actor.getUserName());
            if (actor.getShiftId() == null) { insert.setNull(3, java.sql.Types.INTEGER); }
            else { insert.setLong(3, actor.getShiftId()); }
            insert.setString(4, time.toString());
            insert.setString(5, operation);
            insert.setLong(6, referenceId);
            insert.setString(7, details);
            insert.executeUpdate();
        }
    }

    static void bind(Connection connection, String table, String userColumn,
            String shiftColumn, long id, OperationActor actor) throws SQLException {
        if (actor == null) { return; }
        String sql = "UPDATE " + table + " SET " + userColumn + "=?, " + shiftColumn
                + "=? WHERE id=?";
        try (PreparedStatement update = connection.prepareStatement(sql)) {
            update.setLong(1, actor.getUserId());
            if (actor.getShiftId() == null) { update.setNull(2, java.sql.Types.INTEGER); }
            else { update.setLong(2, actor.getShiftId()); }
            update.setLong(3, id);
            update.executeUpdate();
        }
    }
}
