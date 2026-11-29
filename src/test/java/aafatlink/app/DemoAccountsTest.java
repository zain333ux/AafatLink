package aafatlink.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import aafatlink.domain.account.UserRole;

class DemoAccountsTest {
    private static final AppConfiguration PROJECT = AppConfiguration.from(Map.of(
            AppConfiguration.URL_VARIABLE, "https://demo.example.invalid",
            AppConfiguration.KEY_VARIABLE, "fixture-publishable-key"));

    @Test
    void showsOnlyCompleteCredentialsForTheDesignatedProject() {
        var accounts = DemoAccounts.from(PROJECT, Map.of(
                "AAFATLINK_DEMO_SUPABASE_URL", "https://demo.example.invalid/",
                "AAFATLINK_DEMO_REQUESTER_EMAIL", "demo@example.invalid",
                "AAFATLINK_DEMO_REQUESTER_PASSWORD", "fixture-password",
                "AAFATLINK_DEMO_VOLUNTEER_EMAIL", "missing-password@example.invalid"));

        assertEquals(Set.of(UserRole.REQUESTER), accounts.roles());
        var credentials = accounts.credentials(UserRole.REQUESTER).orElseThrow();
        assertEquals("demo@example.invalid", credentials.email());
        assertEquals("fixture-password", credentials.password());
        assertFalse(credentials.toString().contains(credentials.password()));
    }

    @Test
    void ignoresCredentialsWhenTheProjectDiffersOrWasNotDesignated() {
        var environment = Map.of(
                "AAFATLINK_DEMO_REQUESTER_EMAIL", "demo@example.invalid",
                "AAFATLINK_DEMO_REQUESTER_PASSWORD", "fixture-password");
        assertTrue(DemoAccounts.from(PROJECT, environment).roles().isEmpty());
        assertTrue(DemoAccounts.from(PROJECT, Map.of(
                "AAFATLINK_DEMO_SUPABASE_URL", "https://other.example.invalid",
                "AAFATLINK_DEMO_REQUESTER_EMAIL", "demo@example.invalid",
                "AAFATLINK_DEMO_REQUESTER_PASSWORD", "fixture-password")).roles().isEmpty());
    }
}
