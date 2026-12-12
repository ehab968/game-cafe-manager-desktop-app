package com.gamecafe.gamecafemanager.data.sqlite;

import com.gamecafe.gamecafemanager.data.repository.SQLiteTimestampOrder;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.ResultSet;

final class V17BusinessDayCutoffMigration implements SQLiteMigration {
    @Override public int version() { return 17; }
    @Override public String description() { return "Add effective-dated business day cutoff"; }
    @Override public void apply(Connection connection) throws SQLException {
        try(Statement sql=connection.createStatement()) {
            boolean hasSettings;
            try(ResultSet table=sql.executeQuery(
                    "SELECT 1 FROM sqlite_master WHERE type='table' AND name='application_settings'")) {
                hasSettings=table.next();
            }
            if(hasSettings) {
                sql.execute("ALTER TABLE application_settings ADD COLUMN business_day_cutoff "
                        + "TEXT NOT NULL DEFAULT '04:00'");
            }
            sql.execute("CREATE TABLE business_day_cutoff_rules ("
                    + "effective_at TEXT PRIMARY KEY, cutoff_time TEXT NOT NULL)");
            sql.execute("INSERT INTO business_day_cutoff_rules(effective_at,cutoff_time) "
                    + "VALUES('1970-01-01T00:00:00Z','04:00')");
            if(tableExists(connection,"sessions")
                    && hasColumn(connection,"sessions","status")
                    && hasColumn(connection,"sessions","end_time")) {
                sql.execute("CREATE INDEX sessions_business_time ON sessions("
                        + SQLiteTimestampOrder.expression("end_time")
                        + ") WHERE status='COMPLETED'");
            }
            if(tableExists(connection,"product_sales")) {
                sql.execute("CREATE INDEX product_sales_business_time ON product_sales("
                        + SQLiteTimestampOrder.expression("sold_at") + ")");
            }
            if(tableExists(connection,"cashier_activity")) {
                sql.execute("CREATE INDEX cashier_activity_business_time ON cashier_activity("
                        + SQLiteTimestampOrder.expression("event_time") + ")");
            }
        }
    }
    private boolean tableExists(Connection connection,String name) throws SQLException {
        try(java.sql.PreparedStatement query=connection.prepareStatement(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?")) {
            query.setString(1,name);
            try(ResultSet row=query.executeQuery()) { return row.next(); }
        }
    }
    private boolean hasColumn(Connection connection,String table,String column) throws SQLException {
        try(Statement query=connection.createStatement();
                ResultSet row=query.executeQuery("PRAGMA table_info("+table+")")) {
            while(row.next()) { if(column.equals(row.getString("name"))) { return true; } }
            return false;
        }
    }
}
