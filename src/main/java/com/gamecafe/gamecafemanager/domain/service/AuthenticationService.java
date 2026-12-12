package com.gamecafe.gamecafemanager.domain.service;

import com.gamecafe.gamecafemanager.domain.exception.InvalidCredentialsException;
import com.gamecafe.gamecafemanager.domain.model.User;
import com.gamecafe.gamecafemanager.domain.model.UserAccount;
import com.gamecafe.gamecafemanager.domain.model.OperationActor;
import com.gamecafe.gamecafemanager.domain.repository.ShiftRepository;
import com.gamecafe.gamecafemanager.domain.repository.UserRepository;
import java.time.Clock;
import java.util.Objects;
import java.util.Optional;

/**
 * Maintains the authenticated user for the current desktop process.
 */
public final class AuthenticationService {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private User currentUser;
    private final ShiftRepository shiftRepository;
    private final Clock clock;
    private Long currentShiftId;

    public AuthenticationService(UserRepository userRepository, PasswordHasher passwordHasher) {
        this(userRepository, passwordHasher, null, Clock.systemUTC());
    }

    public AuthenticationService(UserRepository userRepository, PasswordHasher passwordHasher,
            ShiftRepository shiftRepository, Clock clock) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository");
        this.passwordHasher = Objects.requireNonNull(passwordHasher, "passwordHasher");
        this.shiftRepository = shiftRepository;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public synchronized User authenticate(String username, char[] password) {
        String normalizedUsername = username == null ? "" : username.trim();
        UserAccount account = userRepository.findAccountByUsername(normalizedUsername)
                .orElseThrow(InvalidCredentialsException::new);
        if (!account.getUser().isEnabled()
                || !passwordHasher.verify(password, account.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        userRepository.rememberAuthenticatedUser(account.getUser().getId());
        currentUser = account.getUser();
        beginShift(currentUser);
        return currentUser;
    }

    public synchronized Optional<User> restoreRememberedUser() {
        Optional<User> rememberedUser = userRepository.findRememberedUser();
        if (!rememberedUser.isPresent()) {
            return Optional.empty();
        }
        User user = rememberedUser.get();
        if (!user.isEnabled()) {
            userRepository.clearRememberedUser();
            return Optional.empty();
        }
        currentUser = user;
        beginShift(user);
        return Optional.of(user);
    }

    public synchronized void logout() {
        closeShiftForExit();
        userRepository.clearRememberedUser();
        currentUser = null;
    }

    public synchronized void closeShiftForExit() {
        if (shiftRepository != null) {
            shiftRepository.close(currentShiftId, clock.instant());
        }
        currentShiftId = null;
    }

    public synchronized Optional<OperationActor> getOperationActor() {
        return currentUser == null ? Optional.empty() : Optional.of(
                new OperationActor(currentUser.getId(), currentUser.getUsername(),
                        currentShiftId));
    }

    private void beginShift(User user) {
        if (shiftRepository != null) {
            currentShiftId = shiftRepository.beginOrRecover(user, clock.instant());
        }
    }

    public synchronized Optional<User> getCurrentUser() {
        return Optional.ofNullable(currentUser);
    }
}
