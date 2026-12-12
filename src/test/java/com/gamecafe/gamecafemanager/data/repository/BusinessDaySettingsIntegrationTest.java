package com.gamecafe.gamecafemanager.data.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.gamecafe.gamecafemanager.data.sqlite.SQLiteDatabase;
import com.gamecafe.gamecafemanager.domain.model.ApplicationSettings;
import com.gamecafe.gamecafemanager.domain.service.BusinessDayService;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BusinessDaySettingsIntegrationTest {
    @TempDir Path directory;

    @Test void changingCutoffSchedulesNextBoundaryAndPreservesHistory() {
        SQLiteDatabase database=new SQLiteDatabase(directory.resolve("settings.db"));
        database.initialize();
        Instant now=Instant.parse("2026-12-12T12:00:00Z");
        SQLiteSettingsRepository settings=new SQLiteSettingsRepository(database,
                Clock.fixed(now,ZoneOffset.UTC));
        ApplicationSettings old=settings.get();
        assertEquals(LocalTime.of(4,0),old.getBusinessDayCutoff());
        BusinessDayService days=new BusinessDayService(settings,Clock.fixed(now,ZoneOffset.UTC));
        settings.update(new ApplicationSettings(old.getCafeName(),old.getCurrencyDisplay(),
                old.getInvoiceFooter(),old.getMinimumSessionMinutes(),
                old.getBillingRoundingMinutes(),old.getReceiptPrintSettings(),
                LocalTime.of(6,0)));
        assertEquals(LocalTime.of(6,0),settings.get().getBusinessDayCutoff());
        assertEquals(2,settings.findAll().size());
        assertEquals(Instant.parse("2026-12-13T02:00:00Z"),
                settings.findAll().get(1).getEffectiveAt());
        LocalDate previous=LocalDate.of(2026,12,12);
        assertEquals(previous,days.businessDate(Instant.parse("2026-12-13T01:59:59Z")));
        assertEquals(previous,days.businessDate(Instant.parse("2026-12-13T02:00:00Z")));
        assertEquals(Instant.parse("2026-12-13T04:00:00Z"),days.endExclusive(previous));
        SQLiteSettingsRepository reopened=new SQLiteSettingsRepository(database,
                Clock.fixed(now.plusSeconds(3600),ZoneOffset.UTC));
        assertEquals(LocalTime.of(6,0),reopened.get().getBusinessDayCutoff());
        assertEquals(2,reopened.findAll().size());
        SQLiteSettingsRepository later=new SQLiteSettingsRepository(database,
                Clock.fixed(Instant.parse("2026-12-14T12:00:00Z"),ZoneOffset.UTC));
        ApplicationSettings current=later.get();
        later.update(new ApplicationSettings(current.getCafeName(),current.getCurrencyDisplay(),
                current.getInvoiceFooter(),current.getMinimumSessionMinutes(),
                current.getBillingRoundingMinutes(),current.getReceiptPrintSettings(),
                LocalTime.of(5,0)));
        assertEquals(3,later.findAll().size());
        assertEquals(LocalTime.of(6,0),later.findAll().get(1).getCutoff());
        assertEquals(previous,days.businessDate(Instant.parse("2026-12-13T02:00:00Z")));
    }
}
