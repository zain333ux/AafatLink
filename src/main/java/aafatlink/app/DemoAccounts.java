package aafatlink.app;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import aafatlink.domain.account.UserRole;

/** Local sign-in shortcuts for the designated Supabase demo project. */
public final class DemoAccounts {
    private static final String PROJECT_VARIABLE = "AAFATLINK_DEMO_SUPABASE_URL";

    private final Map<UserRole, Credentials> accounts;

    private DemoAccounts(Map<UserRole, Credentials> accounts) {
        this.accounts = Collections.unmodifiableMap(new EnumMap<>(accounts));
    }

    public static DemoAccounts fromEnvironment(AppConfiguration configuration) {
        return from(configuration, System.getenv());
    }

    static DemoAccounts from(AppConfiguration configuration, Map<String, String> environment) {
        var accounts = new EnumMap<UserRole, Credentials>(UserRole.class);
        String demoProject = environment.getOrDefault(PROJECT_VARIABLE, "").strip().replaceFirst("/+$", "");
        String configuredProject = configuration.supabaseUrl()
                .map(url -> url.toString().replaceFirst("/+$", "")).orElse("");
        if (!configuration.isRemoteConfigured() || demoProject.isEmpty() || !demoProject.equals(configuredProject)) {
            return new DemoAccounts(accounts);
        }
        for (UserRole role : UserRole.values()) {
            String prefix = "AAFATLINK_DEMO_" + role.name();
            String email = environment.getOrDefault(prefix + "_EMAIL", "").strip();
            String password = environment.getOrDefault(prefix + "_PASSWORD", "");
            if (!email.isEmpty() && !password.isBlank()) {
                accounts.put(role, new Credentials(email, password));
            }
        }
        return new DemoAccounts(accounts);
    }

    public Set<UserRole> roles() {
        return accounts.keySet();
    }

    public Optional<Credentials> credentials(UserRole role) {
        return Optional.ofNullable(accounts.get(role));
    }

    public record Credentials(String email, String password) {
        @Override
        public String toString() {
            return "Demo credentials [redacted]";
        }
    }
}
