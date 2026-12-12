package com.gamecafe.gamecafemanager.domain.usecase.report;

import com.gamecafe.gamecafemanager.domain.model.CashierReport;
import com.gamecafe.gamecafemanager.domain.model.Permission;
import com.gamecafe.gamecafemanager.domain.repository.CashierReportRepository;
import com.gamecafe.gamecafemanager.domain.service.AuthorizationService;
import java.time.Instant;
import java.time.LocalDate;
import com.gamecafe.gamecafemanager.domain.service.BusinessDayService;
import java.util.Objects;

public final class GetCashierReportUseCase {
    private final CashierReportRepository repository;
    private final AuthorizationService authorization;
    private final BusinessDayService businessDays;
    public GetCashierReportUseCase(CashierReportRepository repository,
            AuthorizationService authorization) {
        this(repository,authorization,null);
    }
    public GetCashierReportUseCase(CashierReportRepository repository,
            AuthorizationService authorization,BusinessDayService businessDays) {
        this.repository=Objects.requireNonNull(repository);
        this.authorization=Objects.requireNonNull(authorization);
        this.businessDays=businessDays;
    }
    public LocalDate currentBusinessDate() {
        return businessDays==null ? LocalDate.now(BusinessDayService.ZONE)
                : businessDays.currentBusinessDate();
    }
    public CashierReport executeDates(LocalDate first,LocalDate last,Long cashierId,
            Long shiftId,Long stationId,String operation) {
        authorization.require(Permission.VIEW_CASHIER_REPORTS);
        Instant[] bounds=businessDays==null
                ? new Instant[]{first.atStartOfDay(BusinessDayService.ZONE).toInstant(),
                    last.plusDays(1).atStartOfDay(BusinessDayService.ZONE).toInstant()}
                : businessDays.range(first,last);
        return execute(bounds[0],bounds[1],cashierId,shiftId,stationId,operation);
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
