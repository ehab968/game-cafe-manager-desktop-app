package com.gamecafe.gamecafemanager.domain.model;

/** A snapshot of the signed-in operator at the time of a database operation. */
public final class OperationActor {
    private final long userId;
    private final String userName;
    private final Long shiftId;

    public OperationActor(long userId, String userName, Long shiftId) {
        this.userId = userId;
        this.userName = userName;
        this.shiftId = shiftId;
    }

    public long getUserId() { return userId; }
    public String getUserName() { return userName; }
    public Long getShiftId() { return shiftId; }
}
