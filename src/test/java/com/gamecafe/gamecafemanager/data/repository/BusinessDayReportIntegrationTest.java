package com.gamecafe.gamecafemanager.data.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.gamecafe.gamecafemanager.data.sqlite.SQLiteDatabase;
import com.gamecafe.gamecafemanager.domain.model.CashierReport;
import com.gamecafe.gamecafemanager.domain.model.CompletedSessionsReport;
import com.gamecafe.gamecafemanager.domain.model.ReportPeriod;
import com.gamecafe.gamecafemanager.domain.service.BusinessDayService;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BusinessDayReportIntegrationTest {
    @TempDir Path directory;

    @Test void checkoutAndSalesReconcileAndShiftActivitySpansBusinessDays() throws Exception {
        SQLiteDatabase database=new SQLiteDatabase(directory.resolve("history.db"));
        database.initialize();
        try(Connection connection=database.openConnection();Statement sql=connection.createStatement()) {
            sql.execute("INSERT INTO users(id,username,role,password_algorithm,password_salt,"
                    + "password_iterations,password_hash) VALUES(1,'Cashier','CASHIER',"
                    + "'test',X'01',1,X'01')");
            sql.execute("INSERT INTO stations(id,name,type,hourly_rate_minor,active) "
                    + "VALUES(1,'PS 1','PLAYSTATION',7500,1)");
            sql.execute("INSERT INTO products(id,name,current_price_minor,stock_quantity,active) "
                    + "VALUES(1,'Water',2000,8,1)");
            sql.execute("INSERT INTO cashier_shifts(id,cashier_id,cashier_name,start_time,"
                    + "end_time,status) VALUES(1,1,'Cashier','2026-12-12T20:00:00Z',"
                    + "'2026-12-13T04:00:00Z','COMPLETED')");
            sql.execute("INSERT INTO sessions(id,station_id,station_name,station_rate_minor,"
                    + "start_time,end_time,status,station_total_minor,gaming_discount_percent,"
                    + "gaming_discount_minor,discounted_gaming_total_minor,products_total_minor,"
                    + "final_total_minor,completed_by_user_id,completed_by_shift_id) VALUES"
                    + "(1,1,'PS 1',7500,'2026-12-12T22:00:00Z',"
                    + "'2026-12-13T01:59:59.999999999Z','COMPLETED',7500,20,1500,6000,4000,"
                    + "10000,1,1)");
            sql.execute("INSERT INTO session_products(session_id,product_id,product_name,"
                    + "quantity,unit_price_minor,line_total_minor) VALUES"
                    + "(1,1,'Water',2,2000,4000)");
            sql.execute("INSERT INTO product_sales(product_id,product_name,unit_price_minor,"
                    + "quantity,line_total_minor,sold_at,sold_by_user_id,sold_by_shift_id) "
                    + "VALUES(1,'Water',2000,1,2000,'2026-12-13T01:59:59.999999999Z',1,1)");
            sql.execute("INSERT INTO product_sales(product_id,product_name,unit_price_minor,"
                    + "quantity,line_total_minor,sold_at,sold_by_user_id,sold_by_shift_id) "
                    + "VALUES(1,'Water',3000,1,3000,'2026-12-13T02:00:00Z',1,1)");
            sql.execute("INSERT INTO cashier_activity(user_id,user_name,shift_id,event_time,"
                    + "operation,reference_id,details) VALUES"
                    + "(1,'Cashier',1,'2026-12-13T01:59:59.999999999Z','CHECKOUT',1,'PS 1'),"
                    + "(1,'Cashier',1,'2026-12-13T02:00:00Z','PRODUCT_SALE',2,'Water')");
        }
        BusinessDayService days=new BusinessDayService(new SQLiteSettingsRepository(database),
                Clock.fixed(Instant.parse("2026-12-13T01:59:59Z"),ZoneOffset.UTC));
        SQLiteReportRepository general=new SQLiteReportRepository(database);
        SQLiteCashierReportRepository cashiers=new SQLiteCashierReportRepository(database);
        LocalDate before=LocalDate.of(2026,12,12);
        Instant[] first=days.range(before,before);
        CompletedSessionsReport firstGeneral=general.getCompletedSessionsReport(
                new ReportPeriod(before,before,first[0],first[1]));
        CashierReport firstCashier=cashiers.load(first[0],first[1],1L,null);
        assertEquals("120.00",firstGeneral.getTotalRevenue().toPlainString());
        assertEquals(firstGeneral.getTotalRevenue(),firstCashier.getTotal());
        assertEquals("60.00",firstCashier.getGaming().toPlainString());
        assertEquals("40.00",firstCashier.getSessionProducts().toPlainString());
        assertEquals(1,firstCashier.getActivities().size());
        assertEquals(2,cashiers.load(first[0],first[1],1L,1L).getActivities().size());
        LocalDate after=before.plusDays(1);
        Instant[] second=days.range(after,after);
        CompletedSessionsReport secondGeneral=general.getCompletedSessionsReport(
                new ReportPeriod(after,after,second[0],second[1]));
        CashierReport secondCashier=cashiers.load(second[0],second[1],1L,null);
        assertEquals("30.00",secondGeneral.getTotalRevenue().toPlainString());
        assertEquals(secondGeneral.getTotalRevenue(),secondCashier.getTotal());
    }
}
