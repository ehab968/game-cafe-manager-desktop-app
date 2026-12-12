package com.gamecafe.gamecafemanager.data.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class V15DualProductPricesMigrationTest {
    @TempDir Path directory;

    @Test
    void copiesLegacyPriceAndPreservesHistoricalSnapshot() throws Exception {
        SQLiteDatabase database = new SQLiteDatabase(directory.resolve("legacy.db"));
        database.initialize();
        try (Connection connection = database.openConnection();
                Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO products(id, name, current_price_minor, "
                    + "price_2_minor, stock_quantity, active) VALUES "
                    + "(7, 'Pepsi', 2000, 2000, 50, 1)");
            statement.execute("INSERT INTO product_sales(product_id, product_name, "
                    + "unit_price_minor, quantity, line_total_minor, sold_at) VALUES "
                    + "(7, 'Pepsi', 2000, 2, 4000, '2026-01-01T00:00:00Z')");
            statement.execute("DELETE FROM schema_migrations WHERE version = 15");
            statement.execute("ALTER TABLE products DROP COLUMN price_2_minor");
            statement.execute("ALTER TABLE product_sales DROP COLUMN price_option");
            statement.execute("ALTER TABLE session_products DROP COLUMN price_option");
        }

        try (Connection connection = database.openConnection()) {
            new V15DualProductPricesMigration().apply(connection);
        }

        try (Connection connection = database.openConnection();
                Statement statement = connection.createStatement();
                ResultSet product = statement.executeQuery("SELECT id, current_price_minor, "
                        + "price_2_minor, stock_quantity FROM products WHERE id = 7")) {
            product.next();
            assertEquals(7, product.getInt("id"));
            assertEquals(2000, product.getInt("current_price_minor"));
            assertEquals(2000, product.getInt("price_2_minor"));
            assertEquals(50, product.getInt("stock_quantity"));
        }
        try (Connection connection = database.openConnection();
                Statement statement = connection.createStatement();
                ResultSet sale = statement.executeQuery("SELECT unit_price_minor, "
                        + "line_total_minor, price_option FROM product_sales")) {
            sale.next();
            assertEquals(2000, sale.getInt("unit_price_minor"));
            assertEquals(4000, sale.getInt("line_total_minor"));
            assertNull(sale.getString("price_option"));
        }
    }
}
