package com.gamecafe.gamecafemanager.domain.model;

import java.time.Instant;
import java.time.LocalTime;
import java.util.Objects;

public final class BusinessDayRule {
    private final Instant effectiveAt;
    private final LocalTime cutoff;
    public BusinessDayRule(Instant effectiveAt, LocalTime cutoff) {
        this.effectiveAt=Objects.requireNonNull(effectiveAt);
        this.cutoff=Objects.requireNonNull(cutoff);
    }
    public Instant getEffectiveAt() { return effectiveAt; }
    public LocalTime getCutoff() { return cutoff; }
}
