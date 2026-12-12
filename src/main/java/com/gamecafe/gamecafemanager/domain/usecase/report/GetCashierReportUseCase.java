package com.gamecafe.gamecafemanager.domain.usecase.report;

import com.gamecafe.gamecafemanager.domain.model.CashierReport;
import com.gamecafe.gamecafemanager.domain.model.Permission;
import com.gamecafe.gamecafemanager.domain.repository.CashierReportRepository;
import com.gamecafe.gamecafemanager.domain.service.AuthorizationService;
import java.time.Instant;
import java.util.Objects;

public final class GetCashierReportUseCase {
    private final CashierReportRepository repository;
    private final AuthorizationService authorization;
    public GetCashierReportUseCase(CashierReportRepository repository,
            AuthorizationService authorization) {
        this.repository=Objects.requireNonNull(repository);
        this.authorization=Objects.requireNonNull(authorization);
    }
    public CashierReport execute(Instant from, Instant until, Long cashierId, Long shiftId) {
        return execute(from,until,cashierId,shiftId,null,null);
    }
    public CashierReport execute(Instant from, Instant until, Long cashierId, Long shiftId,
            Long stationId, String operation) {
        authorization.require(Permission.VIEW_CASHIER_REPORTS);
        if (from == null || until == null || !from.isBefore(until)) {
            throw new IllegalArgumentException("Choose a valid report period");
        }
        return repository.load(from, until, cashierId, shiftId, stationId, operation);
    }
}
