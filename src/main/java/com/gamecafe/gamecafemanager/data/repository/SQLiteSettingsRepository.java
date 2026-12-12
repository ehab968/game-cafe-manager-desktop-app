package com.gamecafe.gamecafemanager.data.repository;

import com.gamecafe.gamecafemanager.core.database.Database;
import com.gamecafe.gamecafemanager.core.database.DatabaseException;
import com.gamecafe.gamecafemanager.domain.model.ApplicationSettings;
import com.gamecafe.gamecafemanager.domain.model.BusinessDayRule;
import com.gamecafe.gamecafemanager.domain.model.ReceiptPaperWidth;
import com.gamecafe.gamecafemanager.domain.model.ReceiptPrintSettings;
import com.gamecafe.gamecafemanager.domain.repository.SettingsRepository;
import com.gamecafe.gamecafemanager.domain.repository.BusinessDayRuleRepository;
import com.gamecafe.gamecafemanager.domain.service.BusinessDayService;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public final class SQLiteSettingsRepository implements SettingsRepository, BusinessDayRuleRepository {

    private final Database database;
    private final Clock clock;

    public SQLiteSettingsRepository(Database database) {
        this(database,Clock.systemUTC());
    }
    public SQLiteSettingsRepository(Database database,Clock clock) {
        this.database = Objects.requireNonNull(database, "database");
        this.clock=Objects.requireNonNull(clock,"clock");
    }

    @Override
    public ApplicationSettings get() {
        ApplicationSettings defaults = ApplicationSettings.defaults();
        return database.executeInTransaction(connection -> {
            insertDefaultsIfMissing(connection, defaults);
            return load(connection);
        });
    }

    @Override
    public ApplicationSettings update(ApplicationSettings settings) {
        String sql = "UPDATE application_settings SET cafe_name = ?, "
                + "currency_display = ?, invoice_footer = ?, "
                + "minimum_session_minutes = ?, billing_rounding_minutes = ?, "
                + "receipt_printer_name = ?, receipt_paper_width_mm = ?, "
                + "auto_print_receipt = ?, business_day_cutoff = ?, "
                + "updated_at = strftime('%Y-%m-%dT%H:%M:%fZ', 'now') WHERE id = 1";
        return database.executeInTransaction(connection -> {
            ApplicationSettings previous=load(connection);
            try(PreparedStatement statement=connection.prepareStatement(sql)) {
                bindSettings(statement,settings);
                if(statement.executeUpdate()==0) {
                    throw new SQLException("Application settings row is missing");
                }
            }
            if(!previous.getBusinessDayCutoff().equals(settings.getBusinessDayCutoff())) {
                scheduleCutoff(connection,settings.getBusinessDayCutoff(),clock.instant());
            }
            return settings;
        });
    }

    @Override public List<BusinessDayRule> findAll() {
        try(Connection connection=database.openConnection()) {
            return loadRules(connection);
        } catch(SQLException failure) {
            throw new DatabaseException("Could not load business day rules",failure);
        }
    }

    private List<BusinessDayRule> loadRules(Connection connection) throws SQLException {
        List<BusinessDayRule> rules=new ArrayList<>();
        try(PreparedStatement query=connection.prepareStatement(
                "SELECT effective_at,cutoff_time FROM business_day_cutoff_rules "
                        + "ORDER BY effective_at"); ResultSet row=query.executeQuery()) {
            while(row.next()) {
                rules.add(new BusinessDayRule(Instant.parse(row.getString(1)),
                        LocalTime.parse(row.getString(2))));
            }
        }
        return rules;
    }

    private void scheduleCutoff(Connection connection,LocalTime cutoff,Instant now)
            throws SQLException {
        List<BusinessDayRule> rules=loadRules(connection);
        LocalTime active=BusinessDayService.DEFAULT_CUTOFF;
        for(BusinessDayRule rule:rules) {
            if(rule.getEffectiveAt().isAfter(now)) { break; }
            active=rule.getCutoff();
        }
        LocalDate date=now.atZone(BusinessDayService.ZONE).toLocalDate();
        Instant effective=date.atTime(active).atZone(BusinessDayService.ZONE).toInstant();
        if(!effective.isAfter(now)) {
            effective=date.plusDays(1).atTime(active).atZone(BusinessDayService.ZONE)
                    .toInstant();
        }
        try(PreparedStatement remove=connection.prepareStatement(
                "DELETE FROM business_day_cutoff_rules "
                        + "WHERE julianday(effective_at)>julianday(?)")) {
            remove.setString(1,now.toString()); remove.executeUpdate();
        }
        if(!cutoff.equals(active)) {
            try(PreparedStatement insert=connection.prepareStatement(
                    "INSERT INTO business_day_cutoff_rules(effective_at,cutoff_time) VALUES(?,?)")) {
                insert.setString(1,effective.toString());
                insert.setString(2,cutoff.toString());
                insert.executeUpdate();
            }
        }
    }

    private void insertDefaultsIfMissing(
            Connection connection,
            ApplicationSettings defaults) throws SQLException {
        String sql = "INSERT OR IGNORE INTO application_settings("
                + "id, cafe_name, currency_display, invoice_footer, "
                + "minimum_session_minutes, billing_rounding_minutes, "
                + "receipt_printer_name, receipt_paper_width_mm, auto_print_receipt, "
                + "business_day_cutoff) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bindSettings(statement, defaults);
            statement.executeUpdate();
        }
    }

    private ApplicationSettings load(Connection connection) throws SQLException {
        String sql = "SELECT cafe_name, currency_display, invoice_footer, "
                + "minimum_session_minutes, billing_rounding_minutes, "
                + "receipt_printer_name, receipt_paper_width_mm, auto_print_receipt, "
                + "business_day_cutoff "
                + "FROM application_settings WHERE id = 1";
        try (PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                throw new SQLException("Application settings could not be initialized");
            }
            return new ApplicationSettings(
                    resultSet.getString("cafe_name"),
                    resultSet.getString("currency_display"),
                    resultSet.getString("invoice_footer"),
                    nullableInteger(resultSet, "minimum_session_minutes"),
                    nullableInteger(resultSet, "billing_rounding_minutes"),
                    new ReceiptPrintSettings(
                            resultSet.getString("receipt_printer_name"),
                            ReceiptPaperWidth.fromMillimeters(
                                    resultSet.getInt("receipt_paper_width_mm")),
                            resultSet.getInt("auto_print_receipt") == 1),
                    LocalTime.parse(resultSet.getString("business_day_cutoff")));
        }
    }

    private void bindSettings(
            PreparedStatement statement,
            ApplicationSettings settings) throws SQLException {
        statement.setString(1, settings.getCafeName());
        statement.setString(2, settings.getCurrencyDisplay());
        statement.setString(3, settings.getInvoiceFooter());
        bindNullableInteger(statement, 4, settings.getMinimumSessionMinutes());
        bindNullableInteger(statement, 5, settings.getBillingRoundingMinutes());
        ReceiptPrintSettings printSettings = settings.getReceiptPrintSettings();
        if (printSettings.getSelectedPrinterName() == null) {
            statement.setNull(6, java.sql.Types.VARCHAR);
        } else {
            statement.setString(6, printSettings.getSelectedPrinterName());
        }
        statement.setInt(7, printSettings.getPaperWidth().getMillimeters());
        statement.setInt(8, printSettings.isAutoPrintAfterCheckout() ? 1 : 0);
        statement.setString(9,settings.getBusinessDayCutoff().toString());
    }

    private void bindNullableInteger(
            PreparedStatement statement,
            int index,
            Integer value) throws SQLException {
        if (value == null) {
            statement.setNull(index, java.sql.Types.INTEGER);
        } else {
            statement.setInt(index, value);
        }
    }

    private Integer nullableInteger(ResultSet resultSet, String column) throws SQLException {
        int value = resultSet.getInt(column);
        return resultSet.wasNull() ? null : value;
    }
}
