package com.gamecafe.gamecafemanager.data.repository;

import com.gamecafe.gamecafemanager.core.database.Database;
import com.gamecafe.gamecafemanager.domain.model.User;
import com.gamecafe.gamecafemanager.domain.repository.ShiftRepository;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.Objects;

public final class SQLiteShiftRepository implements ShiftRepository {
    private final Database database;
    public SQLiteShiftRepository(Database database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    @Override public Long beginOrRecover(User user, Instant now) {
        return database.executeInTransaction(connection -> {
            try (PreparedStatement close = connection.prepareStatement(
                    "UPDATE cashier_shifts SET end_time=?, status='INTERRUPTED', "
                            + "end_estimated=1 WHERE status='ACTIVE' AND cashier_id<>?")) {
                close.setString(1, now.toString());
                close.setLong(2, user.getId());
                close.executeUpdate();
            }
            if (user.getRole() != com.gamecafe.gamecafemanager.domain.model.Role.CASHIER) {
                return null;
            }
            try (PreparedStatement find = connection.prepareStatement(
                    "SELECT id FROM cashier_shifts WHERE cashier_id=? AND status='ACTIVE'")) {
                find.setLong(1, user.getId());
                try (ResultSet result = find.executeQuery()) {
                    if (result.next()) { return result.getLong(1); }
                }
            }
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO cashier_shifts(cashier_id,cashier_name,start_time,status) "
                            + "VALUES(?,?,?,'ACTIVE')", Statement.RETURN_GENERATED_KEYS)) {
                insert.setLong(1, user.getId());
                insert.setString(2, user.getUsername());
                insert.setString(3, now.toString());
                insert.executeUpdate();
                try (ResultSet keys = insert.getGeneratedKeys()) {
                    if (!keys.next()) { throw new SQLException("Shift insert returned no id"); }
                    long id = keys.getLong(1);
                    CashierActivityWriter.record(connection,
                            new com.gamecafe.gamecafemanager.domain.model.OperationActor(
                                    user.getId(), user.getUsername(), id),
                            now, "LOGIN", id, "Automatic shift started");
                    return id;
                }
            }
        });
    }

    @Override public void close(Long shiftId, Instant now) {
        if (shiftId == null) { return; }
        database.executeInTransaction(connection -> {
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE cashier_shifts SET end_time=?,status='COMPLETED' "
                            + "WHERE id=? AND status='ACTIVE'")) {
                update.setString(1, now.toString());
                update.setLong(2, shiftId);
                if (update.executeUpdate() == 1) {
                    try (PreparedStatement user = connection.prepareStatement(
                            "SELECT cashier_id,cashier_name FROM cashier_shifts WHERE id=?")) {
                        user.setLong(1, shiftId);
                        try (ResultSet result = user.executeQuery()) {
                            if (result.next()) {
                                CashierActivityWriter.record(connection,
                                        new com.gamecafe.gamecafemanager.domain.model.OperationActor(
                                                result.getLong(1), result.getString(2), shiftId),
                                        now, "LOGOUT", shiftId, "Shift completed");
                            }
                        }
                    }
                }
            }
            return null;
        });
    }
}
