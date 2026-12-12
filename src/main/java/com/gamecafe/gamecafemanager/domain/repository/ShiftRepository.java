package com.gamecafe.gamecafemanager.domain.repository;

import com.gamecafe.gamecafemanager.domain.model.User;
import java.time.Instant;

public interface ShiftRepository {
    Long beginOrRecover(User user, Instant now);
    void close(Long shiftId, Instant now);
}
