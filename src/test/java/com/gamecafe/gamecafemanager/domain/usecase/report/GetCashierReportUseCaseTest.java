package com.gamecafe.gamecafemanager.domain.usecase.report;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.gamecafe.gamecafemanager.data.repository.SQLiteCashierReportRepository;
import com.gamecafe.gamecafemanager.data.repository.SQLiteUserRepository;
import com.gamecafe.gamecafemanager.data.security.Pbkdf2PasswordHasher;
import com.gamecafe.gamecafemanager.data.sqlite.SQLiteDatabase;
import com.gamecafe.gamecafemanager.domain.exception.AuthorizationException;
import com.gamecafe.gamecafemanager.domain.model.Role;
import com.gamecafe.gamecafemanager.domain.model.User;
import com.gamecafe.gamecafemanager.domain.service.AuthenticationService;
import com.gamecafe.gamecafemanager.domain.service.AuthorizationService;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GetCashierReportUseCaseTest {
    @TempDir Path directory;

    @Test void cashierCannotReadReportButAdminCan() {
        SQLiteDatabase database=new SQLiteDatabase(directory.resolve("users.db"));
        database.initialize();
        SQLiteUserRepository users=new SQLiteUserRepository(database);
        Pbkdf2PasswordHasher hasher=new Pbkdf2PasswordHasher();
        users.create(new User(null,"cashier",Role.CASHIER,true),hasher.hash("secret".toCharArray()));
        users.create(new User(null,"admin",Role.ADMIN,true),hasher.hash("secret".toCharArray()));
        AuthenticationService authentication=new AuthenticationService(users,hasher);
        GetCashierReportUseCase report=new GetCashierReportUseCase(
                new SQLiteCashierReportRepository(database),new AuthorizationService(authentication));
        Instant start=Instant.parse("2026-01-01T00:00:00Z");
        Instant end=Instant.parse("2026-01-02T00:00:00Z");
        authentication.authenticate("cashier","secret".toCharArray());
        assertThrows(AuthorizationException.class,()->report.execute(start,end,null,null));
        authentication.logout();
        authentication.authenticate("admin","secret".toCharArray());
        assertDoesNotThrow(()->report.execute(start,end,null,null));
    }
}
