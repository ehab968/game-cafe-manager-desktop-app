package com.gamecafe.gamecafemanager.data.sqlite;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.ResultSet;

/** Preserves legacy Price 1 and copies it into the new Price 2 column. */
final class V15DualProductPricesMigration implements SQLiteMigration {
    @Override public int version() { return 15; }
    @Override public String description() { return "Add dual product selling prices"; }

    @Override public void apply(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            if (tableExists(connection, "products")) {
                statement.execute("ALTER TABLE products ADD COLUMN price_2_minor "
                        + "INTEGER NOT NULL DEFAULT 0 CHECK (price_2_minor >= 0)");
                statement.executeUpdate("UPDATE products SET price_2_minor = current_price_minor");
            }
            if (tableExists(connection, "product_sales")) {
                statement.execute("ALTER TABLE product_sales ADD COLUMN price_option TEXT "
                        + "CHECK (price_option IN ('PRICE_1', 'PRICE_2'))");
            }
            if (tableExists(connection, "session_products")) {
                statement.execute("ALTER TABLE session_products ADD COLUMN price_option TEXT "
                        + "CHECK (price_option IN ('PRICE_1', 'PRICE_2'))");
            }
        }
    }

    private boolean tableExists(Connection connection, String name) throws SQLException {
        try (java.sql.PreparedStatement query = connection.prepareStatement(
                "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?")) {
            query.setString(1, name);
            try (ResultSet result = query.executeQuery()) {
                return result.next();
            }
        }
    }
}
