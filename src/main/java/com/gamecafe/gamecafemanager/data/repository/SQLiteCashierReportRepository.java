package com.gamecafe.gamecafemanager.data.repository;

import com.gamecafe.gamecafemanager.core.database.Database;
import com.gamecafe.gamecafemanager.domain.model.CashierReport;
import com.gamecafe.gamecafemanager.domain.repository.CashierReportRepository;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Revenue is attributed only at checkout or standalone sale, never at product addition. */
public final class SQLiteCashierReportRepository implements CashierReportRepository {
    private final Database database;
    public SQLiteCashierReportRepository(Database database) {
        this.database=Objects.requireNonNull(database);
    }

    @Override public CashierReport load(Instant from, Instant until,
            Long cashierId, Long shiftId) {
        return load(from,until,cashierId,shiftId,null,null);
    }

    @Override public CashierReport load(Instant from, Instant until,
            Long cashierId, Long shiftId, Long stationId, String operation) {
        return database.executeInTransaction(connection -> {
            List<CashierReport.Row> sessions = new ArrayList<>();
            List<CashierReport.Row> sales = new ArrayList<>();
            List<CashierReport.Row> activities = new ArrayList<>();
            List<CashierReport.Row> shifts = new ArrayList<>();
            long gaming=0, sessionProducts=0, standalone=0, discounts=0, quantity=0;
            String sessionsSql = "SELECT s.*, COALESCE(u.username,'Unassigned') cashier, "
                    + "COALESCE(starter.username,'Unassigned') starter FROM sessions s "
                    + "LEFT JOIN users u ON u.id=s.completed_by_user_id "
                    + "LEFT JOIN users starter ON starter.id=s.started_by_user_id "
                    + "WHERE s.status='COMPLETED' "
                    + "AND " + SQLiteTimestampOrder.expression("s.end_time") + ">=? "
                    + "AND " + SQLiteTimestampOrder.expression("s.end_time") + "<? "
                    + "AND (? IS NULL OR s.completed_by_user_id=?) "
                    + "AND (? IS NULL OR s.completed_by_shift_id=?) "
                    + "AND (? IS NULL OR s.station_id=?) ORDER BY s.end_time DESC";
            String itemsSql = "SELECT p.*, COALESCE(u.username,'Unassigned') operator "
                    + "FROM session_products p LEFT JOIN users u ON u.id=p.added_by_user_id "
                    + "WHERE p.session_id=? ORDER BY p.id";
            try (PreparedStatement query = connection.prepareStatement(sessionsSql);
                    PreparedStatement items = connection.prepareStatement(itemsSql)) {
                bind(query, from, until, cashierId, shiftId);
                bindId(query,7,stationId);
                try (ResultSet row = query.executeQuery()) {
                    while (row.next()) {
                        long id=row.getLong("id");
                        long net=row.getLong("discounted_gaming_total_minor");
                        long products=row.getLong("products_total_minor");
                        gaming=Math.addExact(gaming,net);
                        sessionProducts=Math.addExact(sessionProducts,products);
                        discounts=Math.addExact(discounts,row.getLong("gaming_discount_minor"));
                        Instant startTime=Instant.parse(row.getString("start_time"));
                        Instant endTime=Instant.parse(row.getString("end_time"));
                        List<CashierReport.ProductLine> productLines=new ArrayList<>();
                        items.setLong(1,id);
                        try(ResultSet item=items.executeQuery()) {
                            while(item.next()) {
                                long count=item.getLong("quantity");
                                quantity=Math.addExact(quantity,count);
                                productLines.add(new CashierReport.ProductLine(
                                        item.getString("product_name"),
                                        Objects.toString(item.getString("price_option"),"Legacy"),
                                        money(item.getLong("unit_price_minor")),count,
                                        money(item.getLong("line_total_minor")),
                                        item.getString("operator")));
                            }
                        }
                        String mode=row.getString("session_mode");
                        List<CashierReport.Field> sessionFields=new ArrayList<>(List.of(
                                field("Invoice / session", "#"+id),
                                field("Station",row.getString("station_name")),
                                field("Station type",row.getString("station_type")),
                                field("Status",row.getString("status")),
                                field("Start",startTime),field("End",endTime),
                                field("Duration",Duration.between(startTime,endTime))));
                        if(mode!=null) { sessionFields.add(field("Mode",mode)); }
                        sessionFields.add(field("Hourly rate",money(row.getLong("station_rate_minor"))));
                        List<CashierReport.Section> sections=List.of(
                                section("Session information",sessionFields),
                                section("Cashier information",List.of(
                                        field("Started by",row.getString("starter")),
                                        field("Checkout by",row.getString("cashier")),
                                        field("Start shift",row.getObject("started_by_shift_id")),
                                        field("Checkout shift",row.getObject("completed_by_shift_id")))),
                                section("Payment details",List.of(
                                        field("Gaming cost",money(row.getLong("station_total_minor"))),
                                        field("Gaming discount",row.getInt("gaming_discount_percent")+"%"),
                                        field("Discount amount",money(row.getLong("gaming_discount_minor"))),
                                        field("Net gaming",money(net)),
                                        field("Session products",money(products)),
                                        field("Final total",money(row.getLong("final_total_minor"))))));
                        sessions.add(new CashierReport.Row(id,
                                endTime,row.getString("cashier"),
                                row.getString("station_name") + " · "
                                        + Objects.toString(mode,row.getString("station_type")),
                                money(row.getLong("final_total_minor")),sections,productLines));
                    }
                }
            }
            String salesSql = "SELECT p.*, COALESCE(u.username,'Unassigned') cashier "
                    + "FROM product_sales p LEFT JOIN users u ON u.id=p.sold_by_user_id "
                    + "WHERE " + SQLiteTimestampOrder.expression("p.sold_at") + ">=? "
                    + "AND " + SQLiteTimestampOrder.expression("p.sold_at") + "<? "
                    + "AND (? IS NULL OR p.sold_by_user_id=?) "
                    + "AND (? IS NULL OR p.sold_by_shift_id=?) ORDER BY p.sold_at DESC";
            try (PreparedStatement query = connection.prepareStatement(salesSql)) {
                bind(query,from,until,cashierId,shiftId);
                try (ResultSet row=query.executeQuery()) {
                    while(row.next()) {
                        long line=row.getLong("line_total_minor");
                        standalone=Math.addExact(standalone,line);
                        quantity=Math.addExact(quantity,row.getLong("quantity"));
                        sales.add(new CashierReport.Row(row.getLong("id"),
                                Instant.parse(row.getString("sold_at")),row.getString("cashier"),
                                row.getString("product_name") + " × " + row.getInt("quantity")
                                + " · " + Objects.toString(row.getString("price_option"),"Legacy"),
                                money(line),List.of(
                                        section("Product sale",List.of(
                                                field("Sale ID","#"+row.getLong("id")),
                                                field("Sold at",Instant.parse(row.getString("sold_at"))),
                                                field("Product",row.getString("product_name")),
                                                field("Price option",Objects.toString(
                                                        row.getString("price_option"),"Legacy")),
                                                field("Unit price",money(row.getLong("unit_price_minor"))),
                                                field("Quantity",row.getLong("quantity")))),
                                        section("Cashier information",List.of(
                                                field("Cashier",row.getString("cashier")),
                                                field("Shift",row.getObject("sold_by_shift_id")))),
                                        section("Payment details",List.of(
                                                field("Final total",money(line))))),
                                        List.of()));
                    }
                }
            }
            String activitySql="SELECT * FROM cashier_activity WHERE "
                    + (shiftId==null ? SQLiteTimestampOrder.expression("event_time")
                            + ">=? AND " + SQLiteTimestampOrder.expression("event_time")
                            + "<? AND " : "")
                    + "(? IS NULL OR user_id=?) "
                    + "AND (? IS NULL OR shift_id=?) "
                    + "AND (? IS NULL OR operation=?) ORDER BY event_time DESC,id DESC";
            try(PreparedStatement query=connection.prepareStatement(activitySql)) {
                int offset;
                if(shiftId==null) {
                    bind(query,from,until,cashierId,shiftId); offset=7;
                } else {
                    bindId(query,1,cashierId); bindId(query,3,shiftId); offset=5;
                }
                if(operation==null) {
                    query.setNull(offset,java.sql.Types.VARCHAR);
                    query.setNull(offset+1,java.sql.Types.VARCHAR);
                } else { query.setString(offset,operation); query.setString(offset+1,operation); }
                try(ResultSet row=query.executeQuery()) {
                    while(row.next()) {
                        activities.add(new CashierReport.Row(row.getLong("id"),
                                Instant.parse(row.getString("event_time")),
                                row.getString("user_name"),
                                row.getString("operation") + " · " + row.getString("details")
                                ,BigDecimal.ZERO,List.of(
                                        section("Activity",List.of(
                                                field("Operation",row.getString("operation")),
                                                field("Date and time",Instant.parse(row.getString("event_time"))),
                                                field("Details",row.getString("details")),
                                                field("Reference ID",row.getObject("reference_id")))),
                                        section("Cashier information",List.of(
                                                field("Cashier",row.getString("user_name")),
                                                field("Shift",row.getObject("shift_id"))))),List.of()));
                    }
                }
            }
            String shiftsSql="SELECT * FROM cashier_shifts "
                    + "WHERE " + SQLiteTimestampOrder.expression("start_time") + "<? "
                    + "AND (end_time IS NULL OR "
                    + SQLiteTimestampOrder.expression("end_time") + ">=?) "
                    + "AND (? IS NULL OR cashier_id=?) AND (? IS NULL OR id=?) "
                    + "ORDER BY start_time DESC";
            try(PreparedStatement query=connection.prepareStatement(shiftsSql)) {
                query.setString(1,SQLiteTimestampOrder.key(until));
                query.setString(2,SQLiteTimestampOrder.key(from));
                bindId(query,3,cashierId); bindId(query,5,shiftId);
                try(ResultSet row=query.executeQuery()) {
                    while(row.next()) {
                        shifts.add(new CashierReport.Row(row.getLong("id"),
                                Instant.parse(row.getString("start_time")),
                                row.getString("cashier_name"),row.getString("status")
                                + (row.getInt("end_estimated")==1 ? " · estimated end" : ""),
                                BigDecimal.ZERO,List.of(
                                        section("Shift information",List.of(
                                                field("Shift ID","#"+row.getLong("id")),
                                                field("Status",row.getString("status")),
                                                field("Start",Instant.parse(row.getString("start_time"))),
                                                field("End",row.getString("end_time")==null
                                                        ? null : Instant.parse(row.getString("end_time"))),
                                                field("Duration",Duration.between(
                                                        Instant.parse(row.getString("start_time")),
                                                        Instant.parse(Objects.toString(
                                                                row.getString("end_time"),Instant.now().toString())))),
                                                field("End time estimated",row.getInt("end_estimated")==1
                                                        ? "Yes" : "No"))),
                                        section("Cashier information",List.of(
                                                field("Cashier",row.getString("cashier_name")),
                                                field("Cashier ID",row.getLong("cashier_id"))))),List.of()));
                    }
                }
            }
            return new CashierReport(sessions,sales,activities,shifts,
                    money(gaming),money(sessionProducts),money(standalone),
                    money(discounts),quantity);
        });
    }

    private void bind(PreparedStatement query,Instant from,Instant until,
            Long cashier,Long shift) throws SQLException {
        query.setString(1,SQLiteTimestampOrder.key(from));
        query.setString(2,SQLiteTimestampOrder.key(until));
        bindId(query,3,cashier); bindId(query,5,shift);
    }
    private void bindId(PreparedStatement query,int index,Long id) throws SQLException {
        if(id==null) {
            query.setNull(index,java.sql.Types.INTEGER);
            query.setNull(index+1,java.sql.Types.INTEGER);
        } else { query.setLong(index,id); query.setLong(index+1,id); }
    }
    private BigDecimal money(long minor) { return BigDecimal.valueOf(minor,2); }
    private CashierReport.Field field(String label,Object value) {
        return new CashierReport.Field(label,value);
    }
    private CashierReport.Section section(String title,List<CashierReport.Field> fields) {
        return new CashierReport.Section(title,fields);
    }
}
