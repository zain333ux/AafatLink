package aafatlink.application;

import java.util.Objects;

import aafatlink.domain.account.UserRole;
import aafatlink.app.SessionManager;
import aafatlink.app.SessionUser;
import aafatlink.domain.account.AccountProfile;
import aafatlink.domain.account.AccountStatus;
import aafatlink.domain.auth.AuthSession;
import aafatlink.domain.auth.RegistrationResult;
import aafatlink.repository.AccountRepository;
import aafatlink.service.AuthService;

/** Coordinates Auth and database-authoritative account loading outside JavaFX. */
public final class AuthenticationController {
    private final AuthService authService;
    private final AccountRepository accounts;
    private final SessionManager sessions;

    public AuthenticationController(AuthService authService, AccountRepository accounts, SessionManager sessions) {
        this.authService = Objects.requireNonNull(authService, "authService");
        this.accounts = Objects.requireNonNull(accounts, "accounts");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
    }

    public SessionUser signIn(String email, String password) {
        return signIn(email, password, null);
    }

    public SessionUser signInDemo(String email, String password, UserRole expectedRole) {
        return signIn(email, password, Objects.requireNonNull(expectedRole, "expectedRole"));
    }

    private SessionUser signIn(String email, String password, UserRole expectedRole) {
        AuthSession authentication = authService.signIn(email, password);
        AccountProfile profile = accounts.findCurrentAccount(authentication);
        if (profile.status() != AccountStatus.ACTIVE) {
            throw rejectSignIn(authentication, "This AafatLink account is "
                    + profile.status().name().toLowerCase() + ". Contact an administrator for help.");
        }
        if (expectedRole != null && profile.role() != expectedRole) {
            throw rejectSignIn(authentication, "The configured demo account does not have the selected role.");
        }
        sessions.startAuthenticatedSession(authentication, profile);
        return sessions.currentUser().orElseThrow();
    }

    private AccountAccessException rejectSignIn(AuthSession authentication, String message) {
        AccountAccessException rejection = new AccountAccessException(message);
        try {
            authService.logout(authentication.accessToken());
        } catch (RuntimeException failure) {
            rejection.addSuppressed(failure);
        } finally {
            sessions.logout();
        }
        return rejection;
    }

    public RegistrationResult register(String displayName, String email, String password, UserRole accountType) {
        return authService.register(displayName, email, password, accountType);
    }

    public void logout() {
        String accessToken = sessions.authSession().map(AuthSession::accessToken).orElse(null);
        try {
            if (accessToken != null) {
                authService.logout(accessToken);
            }
        } finally {
            sessions.logout();
        }
    }
}
