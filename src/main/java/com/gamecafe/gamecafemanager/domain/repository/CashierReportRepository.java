package com.gamecafe.gamecafemanager.domain.repository;

import com.gamecafe.gamecafemanager.domain.model.CashierReport;
import java.time.Instant;

public interface CashierReportRepository {
    CashierReport load(Instant from, Instant until, Long cashierId, Long shiftId);
    CashierReport load(Instant from, Instant until, Long cashierId, Long shiftId,
            Long stationId, String operation);
}
