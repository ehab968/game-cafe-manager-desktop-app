package com.gamecafe.gamecafemanager.data.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.gamecafe.gamecafemanager.data.repository.SQLiteShiftRepository;
import com.gamecafe.gamecafemanager.domain.model.Role;
import com.gamecafe.gamecafemanager.domain.model.User;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class V16CashierShiftsMigrationTest {
    @TempDir Path directory;

    @Test void preservesV15HistoricalDataWithoutInventingCashier() throws Exception {
        SQLiteDatabase database = new SQLiteDatabase(directory.resolve("legacy.db"));
        try (Connection connection = database.openConnection()) {
            SQLiteMigration[] old = {new V1InitialSchemaMigration(),
                new V2StationNameNoCaseMigration(), new V3SessionTotalsMigration(),
                new V4ProductNameNoCaseMigration(), new V5SessionProductLineTotalMigration(),
                new V6SessionStationTypeSnapshotMigration(), new V7UsersMigration(),
                new V8CompletedSessionReportIndexMigration(), new V9ApplicationSettingsMigration(),
                new V10RememberedAuthenticationMigration(), new V11StationSessionModePricingMigration(),
                new V12ReceiptPrintingSettingsMigration(), new V13StandaloneProductSalesMigration(),
                new V14GamingDiscountMigration(), new V15DualProductPricesMigration()};
            for (SQLiteMigration migration : old) { migration.apply(connection); }
            try (Statement sql=connection.createStatement()) {
                sql.execute("CREATE TABLE schema_migrations(version INTEGER PRIMARY KEY, "
                        + "description TEXT NOT NULL)");
                for(int version=1;version<=15;version++) {
                    sql.execute("INSERT INTO schema_migrations(version,description) VALUES("
                            + version + ",'legacy')");
                }
                sql.execute("INSERT INTO stations(id,name,type,hourly_rate_minor,active) "
                        + "VALUES(1,'PS 1','PLAYSTATION',5000,1)");
                sql.execute("INSERT INTO products(id,name,current_price_minor,stock_quantity,active) "
                        + "VALUES(1,'Water',1000,9,1)");
                sql.execute("INSERT INTO sessions(id,station_id,station_name,station_rate_minor,"
                        + "start_time,end_time,status,station_total_minor,products_total_minor,"
                        + "final_total_minor) VALUES(1,1,'PS 1',5000,'2026-01-01T10:00:00Z',"
                        + "'2026-01-01T11:00:00Z','COMPLETED',5000,0,5000)");
                sql.execute("INSERT INTO product_sales(id,product_id,product_name,unit_price_minor,"
                        + "quantity,line_total_minor,sold_at) VALUES(1,1,'Water',1000,1,1000,"
                        + "'2026-01-01T11:00:00Z')");
            }
        }
        database.initialize();
        try (Connection connection = database.openConnection()) {
            try (Statement sql=connection.createStatement();
                    ResultSet version=sql.executeQuery("SELECT MAX(version) FROM schema_migrations")) {
                assertTrue(version.next());
                assertEquals(17,version.getInt(1));
            }
            try (Statement sql=connection.createStatement();
                    ResultSet row=sql.executeQuery("SELECT s.station_name,s.station_total_minor,"
                            + "s.completed_by_user_id,p.stock_quantity FROM sessions s,products p "
                            + "WHERE s.id=1 AND p.id=1")) {
                assertTrue(row.next());
                assertEquals("PS 1",row.getString(1));
                assertEquals(5000,row.getLong(2));
                assertNull(row.getObject(3));
                assertEquals(9,row.getInt(4));
            }
        }
    }

    @Test void recoversInterruptedShiftAndCreatesMultipleDailyShifts() throws Exception {
        SQLiteDatabase database=new SQLiteDatabase(directory.resolve("shifts.db"));
        database.initialize();
        try(Connection connection=database.openConnection(); Statement sql=connection.createStatement()) {
            sql.execute("INSERT INTO users(id,username,role,password_algorithm,password_salt,"
                    + "password_iterations,password_hash) VALUES "
                    + "(1,'Ahmed','CASHIER','test',X'01',1,X'01'),"
                    + "(2,'Mohamed','CASHIER','test',X'01',1,X'01')");
        }
        SQLiteShiftRepository shifts=new SQLiteShiftRepository(database);
        User ahmed=new User(1L,"Ahmed",Role.CASHIER,true);
        User mohamed=new User(2L,"Mohamed",Role.CASHIER,true);
        Instant first=Instant.parse("2026-01-01T08:00:00Z");
        Long firstId=shifts.beginOrRecover(ahmed,first);
        assertEquals(firstId,shifts.beginOrRecover(ahmed,first.plusSeconds(30)));
        shifts.beginOrRecover(mohamed,first.plusSeconds(3600));
        try(Connection connection=database.openConnection(); Statement sql=connection.createStatement();
                ResultSet row=sql.executeQuery("SELECT status,end_estimated FROM cashier_shifts "
                        + "WHERE id="+firstId)) {
            assertTrue(row.next());
            assertEquals("INTERRUPTED",row.getString(1));
            assertEquals(1,row.getInt(2));
        }
        Long secondId=shifts.beginOrRecover(ahmed,first.plusSeconds(7200));
        assertTrue(!firstId.equals(secondId));
        shifts.close(secondId,first.plusSeconds(10800));
        try(Connection connection=database.openConnection(); Statement sql=connection.createStatement();
                ResultSet row=sql.executeQuery("SELECT COUNT(*) FROM cashier_shifts "
                        + "WHERE cashier_id=1")) {
            assertTrue(row.next());
            assertEquals(2,row.getInt(1));
        }
    }
}
