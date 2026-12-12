package com.gamecafe.gamecafemanager.domain.service;

import com.gamecafe.gamecafemanager.domain.model.BusinessDayRule;
import com.gamecafe.gamecafemanager.domain.repository.BusinessDayRuleRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Resolves historical business dates using the rule effective at each timestamp. */
public final class BusinessDayService {
    public static final ZoneId ZONE=ZoneId.of("Africa/Cairo");
    public static final LocalTime DEFAULT_CUTOFF=LocalTime.of(4,0);
    private final BusinessDayRuleRepository repository;
    private final Clock clock;

    public BusinessDayService(BusinessDayRuleRepository repository, Clock clock) {
        this.repository=Objects.requireNonNull(repository);
        this.clock=Objects.requireNonNull(clock);
    }

    public LocalDate currentBusinessDate() { return businessDate(clock.instant()); }

    public LocalDate businessDate(Instant timestamp) {
        LocalTime cutoff=ruleAt(timestamp,rules()).getCutoff();
        java.time.ZonedDateTime local=timestamp.atZone(ZONE);
        Instant boundary=local.toLocalDate().atTime(cutoff).atZone(ZONE).toInstant();
        return timestamp.isBefore(boundary)
                ? local.toLocalDate().minusDays(1) : local.toLocalDate();
    }

    /** Start inclusive, end exclusive. A rule change is scheduled at a boundary. */
    public Instant[] range(LocalDate first, LocalDate last) {
        Objects.requireNonNull(first); Objects.requireNonNull(last);
        if(last.isBefore(first)) { throw new IllegalArgumentException("Invalid business date range"); }
        List<BusinessDayRule> history=rules();
        Instant start=null, end=null;
        for(int i=0;i<history.size();i++) {
            BusinessDayRule rule=history.get(i);
            Instant segmentStart=rule.getEffectiveAt();
            Instant segmentEnd=i+1<history.size()
                    ? history.get(i+1).getEffectiveAt() : Instant.MAX;
            Instant candidateStart=first.atTime(rule.getCutoff()).atZone(ZONE).toInstant();
            Instant candidateEnd=last.plusDays(1).atTime(rule.getCutoff()).atZone(ZONE).toInstant();
            Instant overlapStart=candidateStart.isAfter(segmentStart)?candidateStart:segmentStart;
            Instant overlapEnd=candidateEnd.isBefore(segmentEnd)?candidateEnd:segmentEnd;
            if(overlapStart.isBefore(overlapEnd)) {
                if(start==null || overlapStart.isBefore(start)) { start=overlapStart; }
                if(end==null || overlapEnd.isAfter(end)) { end=overlapEnd; }
            }
        }
        if(start==null) { throw new IllegalArgumentException("Business date has no time range"); }
        return new Instant[]{start,end};
    }

    public Instant start(LocalDate date) { return range(date,date)[0]; }
    public Instant endExclusive(LocalDate date) { return range(date,date)[1]; }

    private List<BusinessDayRule> rules() {
        List<BusinessDayRule> history=new ArrayList<>(repository.findAll());
        if(history.isEmpty()) {
            history.add(new BusinessDayRule(Instant.EPOCH,DEFAULT_CUTOFF));
        }
        history.sort(Comparator.comparing(BusinessDayRule::getEffectiveAt));
        return history;
    }

    private BusinessDayRule ruleAt(Instant timestamp,List<BusinessDayRule> rules) {
        BusinessDayRule active=rules.get(0);
        for(BusinessDayRule rule:rules) {
            if(rule.getEffectiveAt().isAfter(timestamp)) { break; }
            active=rule;
        }
        return active;
    }
}
