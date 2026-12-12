package com.gamecafe.gamecafemanager.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.gamecafe.gamecafemanager.domain.model.BusinessDayRule;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.zone.ZoneOffsetTransition;
import java.util.List;
import org.junit.jupiter.api.Test;

class BusinessDayServiceTest {
    private BusinessDayService service(Instant now,List<BusinessDayRule> rules) {
        return new BusinessDayService(()->rules,Clock.fixed(now,ZoneOffset.UTC));
    }

    @Test void midnightAndFourAmBelongToCorrectBusinessDate() {
        BusinessDayService days=service(Instant.parse("2026-12-13T00:59:00Z"),
                List.of(new BusinessDayRule(Instant.EPOCH,LocalTime.of(4,0))));
        LocalDate dec12=LocalDate.of(2026,12,12);
        assertEquals(dec12,days.businessDate(Instant.parse("2026-12-12T21:59:00Z")));
        assertEquals(dec12,days.businessDate(Instant.parse("2026-12-12T22:00:00Z")));
        assertEquals(dec12,days.businessDate(Instant.parse("2026-12-13T01:59:59.999Z")));
        assertEquals(dec12.plusDays(1),days.businessDate(
                Instant.parse("2026-12-13T02:00:00Z")));
        assertEquals(dec12,days.currentBusinessDate());
        assertEquals(Instant.parse("2026-12-12T02:00:00Z"),days.start(dec12));
        assertEquals(Instant.parse("2026-12-13T02:00:00Z"),days.endExclusive(dec12));
        assertEquals(days.endExclusive(dec12),days.start(dec12.plusDays(1)));
    }

    @Test void customCutoffAndMonthYearRangesUseExclusiveEnd() {
        BusinessDayService days=service(Instant.parse("2027-01-01T00:00:00Z"),
                List.of(new BusinessDayRule(Instant.EPOCH,LocalTime.of(6,30))));
        LocalDate last=LocalDate.of(2026,12,31);
        Instant[] range=days.range(last,last.plusDays(1));
        assertEquals(last,days.businessDate(range[0]));
        assertEquals(last.plusDays(2),days.businessDate(range[1]));
        assertEquals(range[1],days.start(last.plusDays(2)));
        assertEquals(last,days.businessDate(range[1].minusNanos(1)).minusDays(1));
        Instant[] week=days.range(LocalDate.of(2026,12,28),last.plusDays(3));
        assertEquals(days.start(LocalDate.of(2026,12,28)),week[0]);
        assertEquals(days.endExclusive(LocalDate.of(2027,1,3)),week[1]);
        Instant[] month=days.range(LocalDate.of(2026,12,1),last);
        assertEquals(days.start(LocalDate.of(2026,12,1)),month[0]);
        assertEquals(days.endExclusive(last),month[1]);
    }

    @Test void effectiveRulePreservesEarlierClassification() {
        Instant change=Instant.parse("2026-12-13T02:00:00Z");
        BusinessDayService days=service(change,List.of(
                new BusinessDayRule(Instant.EPOCH,LocalTime.of(4,0)),
                new BusinessDayRule(change,LocalTime.of(6,0))));
        LocalDate previous=LocalDate.of(2026,12,12);
        assertEquals(previous,days.businessDate(change.minusNanos(1)));
        assertEquals(previous,days.businessDate(change));
        assertEquals(previous.plusDays(1),days.businessDate(change.plusSeconds(7200)));
        assertEquals(change.plusSeconds(7200),days.endExclusive(previous));
        assertEquals(days.endExclusive(previous),days.start(previous.plusDays(1)));
    }

    @Test void earlierCutoffBeginsAtNextEstablishedBoundary() {
        Instant change=Instant.parse("2026-12-13T02:00:00Z");
        BusinessDayService days=service(change,List.of(
                new BusinessDayRule(Instant.EPOCH,LocalTime.of(4,0)),
                new BusinessDayRule(change,LocalTime.of(2,0))));
        LocalDate prior=LocalDate.of(2026,12,12);
        assertEquals(prior,days.businessDate(change.minusNanos(1)));
        assertEquals(prior.plusDays(1),days.businessDate(change));
        assertEquals(change,days.endExclusive(prior));
        assertEquals(change,days.start(prior.plusDays(1)));
    }

    @Test void daylightSavingGapUsesResolvedBoundaryInstant() {
        ZoneOffsetTransition transition=BusinessDayService.ZONE.getRules()
                .nextTransition(Instant.parse("2026-01-01T00:00:00Z"));
        LocalDate day=transition.getDateTimeBefore().toLocalDate();
        LocalTime cutoff=transition.getDateTimeBefore().toLocalTime().plusMinutes(30);
        BusinessDayService days=service(transition.getInstant(),
                List.of(new BusinessDayRule(Instant.EPOCH,cutoff)));
        assertTrue(days.start(day).isAfter(transition.getInstant()));
        assertEquals(day.minusDays(1),days.businessDate(transition.getInstant()));
        assertEquals(day,days.businessDate(days.start(day)));
    }
}
