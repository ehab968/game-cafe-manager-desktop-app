package com.gamecafe.gamecafemanager.data.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.gamecafe.gamecafemanager.data.sqlite.SQLiteDatabase;
import com.gamecafe.gamecafemanager.domain.model.CashierReport;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SQLiteCashierReportRepositoryTest {
    @TempDir Path directory;

    @Test void checkoutRevenueBelongsToCollectorAndProductsAreNotDoubleCounted() throws Exception {
        SQLiteDatabase database=new SQLiteDatabase(directory.resolve("report.db"));
        database.initialize();
        try(Connection connection=database.openConnection(); Statement sql=connection.createStatement()) {
            sql.execute("INSERT INTO users(id,username,role,password_algorithm,password_salt,"
                    + "password_iterations,password_hash) VALUES "
                    + "(1,'Ahmed','CASHIER','test',X'01',1,X'01'),"
                    + "(2,'Mohamed','CASHIER','test',X'01',1,X'01')");
            sql.execute("INSERT INTO stations(id,name,type,hourly_rate_minor,active) "
                    + "VALUES(1,'PS 1','PLAYSTATION',10000,1)");
            sql.execute("INSERT INTO products(id,name,current_price_minor,stock_quantity,active) "
                    + "VALUES(1,'Water',2000,8,1)");
            sql.execute("INSERT INTO cashier_shifts(id,cashier_id,cashier_name,start_time,status) "
                    + "VALUES(1,1,'Ahmed','2026-01-01T08:00:00Z','ACTIVE')");
            sql.execute("INSERT INTO cashier_shifts(id,cashier_id,cashier_name,start_time,status) "
                    + "VALUES(2,2,'Mohamed','2026-01-01T10:00:00Z','ACTIVE')");
            sql.execute("INSERT INTO sessions(id,station_id,station_name,station_rate_minor,"
                    + "start_time,end_time,status,station_total_minor,gaming_discount_percent,"
                    + "gaming_discount_minor,discounted_gaming_total_minor,products_total_minor,"
                    + "final_total_minor,started_by_user_id,started_by_shift_id,completed_by_user_id,"
                    + "completed_by_shift_id) VALUES(1,1,'PS 1',10000,'2026-01-01T09:00:00Z',"
                    + "'2026-01-01T11:00:00Z','COMPLETED',20000,20,4000,16000,4000,20000,"
                    + "1,1,2,2)");
            sql.execute("INSERT INTO session_products(session_id,product_id,product_name,"
                    + "quantity,unit_price_minor,line_total_minor,added_by_user_id,added_by_shift_id,"
                    + "price_option) VALUES(1,1,'Water',2,2000,4000,1,1,'PRICE_2')");
            sql.execute("INSERT INTO product_sales(product_id,product_name,unit_price_minor,"
                    + "quantity,line_total_minor,sold_at,sold_by_user_id,sold_by_shift_id,"
                    + "price_option) VALUES(1,'Water',2000,1,2000,'2026-01-01T12:00:00Z',"
                    + "2,2,'PRICE_1')");
            sql.execute("INSERT INTO cashier_activity(user_id,user_name,shift_id,event_time,"
                    + "operation,reference_id,details) VALUES(2,'Mohamed',2,"
                    + "'2026-01-01T12:00:00Z','PRODUCT_SALE',1,'Water')");
        }
        SQLiteCashierReportRepository repository=new SQLiteCashierReportRepository(database);
        Instant from=Instant.parse("2026-01-01T00:00:00Z");
        Instant until=Instant.parse("2026-01-02T00:00:00Z");
        CashierReport ahmed=repository.load(from,until,1L,null);
        assertEquals(0,ahmed.getSessions().size());
        assertEquals("0.00",ahmed.getTotal().toPlainString());
        CashierReport mohamed=repository.load(from,until,2L,null);
        assertEquals("220.00",mohamed.getTotal().toPlainString());
        assertEquals("160.00",mohamed.getGaming().toPlainString());
        assertEquals("40.00",mohamed.getSessionProducts().toPlainString());
        assertEquals("20.00",mohamed.getStandalone().toPlainString());
        assertEquals("40.00",mohamed.getDiscounts().toPlainString());
        assertEquals(3,mohamed.getQuantity());
        assertEquals("Ahmed",mohamed.getSessions().get(0).getProducts().get(0).getAddedBy());
        assertEquals("PRICE_2",mohamed.getSessions().get(0).getProducts().get(0).getPriceOption());
        assertEquals("40.00",mohamed.getSessions().get(0).getProducts().get(0)
                .getSubtotal().toPlainString());
        assertEquals("220.00",repository.load(from,until,null,null).getTotal().toPlainString());
        assertEquals(1,repository.load(from,until,2L,2L,1L,"PRODUCT_SALE")
                .getActivities().size());
        assertEquals(0,repository.load(from,until,2L,2L,99L,"CHECKOUT")
                .getSessions().size());
    }
}
