package aafatlink.ui;

import java.util.Objects;

import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;
import aafatlink.application.AuthenticationController;
import aafatlink.app.AppConfiguration;
import aafatlink.app.DemoAccounts;
import aafatlink.domain.account.UserRole;

/** Presentation controller for the Phase 1 authentication foundation. */
public final class LoginViewController {
    private final ViewRouter router;
    private final AppConfiguration configuration;
    private final AuthenticationController authentication;
    private final DemoAccounts demoAccounts;
    private boolean busy;

    @FXML
    private Label demoStatusLabel;
    @FXML
    private Button demoSignInButton;
    @FXML
    private ComboBox<UserRole> demoRoleBox;
    @FXML
    private Label configurationModeLabel;
    @FXML
    private TextField emailField;
    @FXML
    private PasswordField passwordField;
    @FXML
    private Button signInButton;
    @FXML
    private Label loginMessageLabel;
    @FXML
    private Button registrationButton;
    @FXML
    private Button recoveryButton;

    public LoginViewController(ViewRouter router, AppConfiguration configuration,
            AuthenticationController authentication) {
        this.router = Objects.requireNonNull(router, "router");
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        this.authentication = authentication;
        this.demoAccounts = DemoAccounts.fromEnvironment(configuration);
    }

    @FXML
    private void initialize() {
        demoRoleBox.setItems(FXCollections.observableArrayList(UserRole.values()));
        demoRoleBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(UserRole role) {
                return role == null ? "" : role.displayName();
            }

            @Override
            public UserRole fromString(String value) {
                return null;
            }
        });
        demoRoleBox.getSelectionModel().select(demoAccounts.roles().stream().findFirst().orElse(UserRole.REQUESTER));
        configurationModeLabel.setText("Supabase connection is not configured.");
        boolean connected = configuration.isRemoteConfigured() && authentication != null;
        configurationModeLabel.setVisible(!connected);
        configurationModeLabel.setManaged(!connected);
        signInButton.setText(connected ? "Sign in" : "Sign-in unavailable");
        demoRoleBox.valueProperty().addListener((observable, previous, selected) -> updateDemoAvailability());
        setBusy(false);
    }

    @FXML
    private void signInAsDemo() {
        UserRole role = demoRoleBox.getValue();
        demoAccounts.credentials(role).ifPresent(credentials ->
                authenticate(() -> authentication.signInDemo(credentials.email(), credentials.password(), role)));
    }

    @FXML
    private void openRegistration() {
        router.showRegistration();
    }

    @FXML
    private void openPasswordRecovery() {
        router.showPasswordRecovery();
    }

    @FXML
    private void signIn() {
        String email = emailField.getText();
        String password = passwordField.getText();
        authenticate(() -> authentication.signIn(email, password));
    }

    private void authenticate(Runnable signIn) {
        if (authentication == null || busy) {
            return;
        }
        setBusy(true);
        loginMessageLabel.setText("Signing in securely…");
        loginMessageLabel.getStyleClass().removeAll("form-error", "form-success");
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() {
                signIn.run();
                return null;
            }
        };
        task.setOnSucceeded(event -> {
            passwordField.clear();
            router.showShell();
        });
        task.setOnFailed(event -> {
            setBusy(false);
            Throwable failure = task.getException();
            loginMessageLabel.setText(failure == null || failure.getMessage() == null
                    ? "Sign in failed. Please try again." : failure.getMessage());
            loginMessageLabel.getStyleClass().add("form-error");
        });
        Thread worker = new Thread(task, "aafatlink-auth-sign-in");
        worker.setDaemon(true);
        worker.start();
    }

    private void setBusy(boolean busy) {
        this.busy = busy;
        boolean disabled = busy || authentication == null;
        emailField.setDisable(disabled);
        passwordField.setDisable(disabled);
        signInButton.setDisable(disabled);
        registrationButton.setDisable(disabled);
        recoveryButton.setDisable(disabled);
        demoRoleBox.setDisable(busy);
        updateDemoAvailability();
    }

    private void updateDemoAvailability() {
        boolean configured = authentication != null && demoAccounts.credentials(demoRoleBox.getValue()).isPresent();
        demoSignInButton.setDisable(busy || !configured);
        demoStatusLabel.setText(configured
                ? "Opens the test account and saves changes to the demo database."
                : "This role needs a Supabase test account configured for this launch.");
    }
}
