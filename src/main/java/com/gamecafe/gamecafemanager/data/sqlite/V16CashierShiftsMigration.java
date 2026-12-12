package com.gamecafe.gamecafemanager.data.sqlite;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.ResultSet;

/** Attribution is nullable because historical transactions have no known operator. */
final class V16CashierShiftsMigration implements SQLiteMigration {
    @Override public int version() { return 16; }
    @Override public String description() { return "Add cashier shifts and transaction attribution"; }

    @Override public void apply(Connection connection) throws SQLException {
        try (Statement sql = connection.createStatement()) {
            sql.execute("CREATE TABLE cashier_shifts (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "cashier_id INTEGER NOT NULL REFERENCES users(id), "
                    + "cashier_name TEXT NOT NULL, start_time TEXT NOT NULL, end_time TEXT, "
                    + "status TEXT NOT NULL CHECK(status IN ('ACTIVE','COMPLETED','INTERRUPTED')), "
                    + "end_estimated INTEGER NOT NULL DEFAULT 0 CHECK(end_estimated IN (0,1)))");
            sql.execute("CREATE UNIQUE INDEX one_active_shift_per_cashier "
                    + "ON cashier_shifts(cashier_id) WHERE status='ACTIVE'");
            sql.execute("CREATE INDEX cashier_shifts_period ON cashier_shifts(start_time, cashier_id)");
            sql.execute("CREATE TABLE cashier_activity (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "user_id INTEGER REFERENCES users(id), user_name TEXT, "
                    + "shift_id INTEGER REFERENCES cashier_shifts(id), event_time TEXT NOT NULL, "
                    + "operation TEXT NOT NULL, reference_id INTEGER, details TEXT NOT NULL)");
            sql.execute("CREATE INDEX cashier_activity_period ON cashier_activity(event_time, user_id, shift_id)");
            if (tableExists(connection, "sessions")) {
                sql.execute("ALTER TABLE sessions ADD COLUMN started_by_user_id INTEGER REFERENCES users(id)");
                sql.execute("ALTER TABLE sessions ADD COLUMN started_by_shift_id INTEGER REFERENCES cashier_shifts(id)");
                sql.execute("ALTER TABLE sessions ADD COLUMN completed_by_user_id INTEGER REFERENCES users(id)");
                sql.execute("ALTER TABLE sessions ADD COLUMN completed_by_shift_id INTEGER REFERENCES cashier_shifts(id)");
                if (hasColumn(connection, "sessions", "end_time")) {
                    sql.execute("CREATE INDEX sessions_cashier_checkout ON sessions(completed_by_user_id, end_time)");
                }
            }
            if (tableExists(connection, "session_products")) {
                sql.execute("ALTER TABLE session_products ADD COLUMN added_by_user_id INTEGER REFERENCES users(id)");
                sql.execute("ALTER TABLE session_products ADD COLUMN added_by_shift_id INTEGER REFERENCES cashier_shifts(id)");
            }
            if (tableExists(connection, "product_sales")) {
                sql.execute("ALTER TABLE product_sales ADD COLUMN sold_by_user_id INTEGER REFERENCES users(id)");
                sql.execute("ALTER TABLE product_sales ADD COLUMN sold_by_shift_id INTEGER REFERENCES cashier_shifts(id)");
                sql.execute("CREATE INDEX product_sales_cashier ON product_sales(sold_by_user_id, sold_at)");
            }
        }
    }

    private boolean tableExists(Connection connection, String name) throws SQLException {
        try (java.sql.PreparedStatement query = connection.prepareStatement(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?")) {
            query.setString(1, name);
            try (ResultSet result = query.executeQuery()) { return result.next(); }
        }
    }

    private boolean hasColumn(Connection connection, String table, String column)
            throws SQLException {
        try (Statement query = connection.createStatement();
                ResultSet result = query.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (result.next()) {
                if (column.equals(result.getString("name"))) { return true; }
            }
            return false;
        }
    }
}
