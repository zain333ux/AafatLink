package aafatlink.ui;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import aafatlink.application.AuthenticationController;
import aafatlink.application.PasswordRecoveryCoordinator;
import aafatlink.application.DashboardController;
import aafatlink.application.RequestController;
import aafatlink.application.RequestReviewController;
import aafatlink.application.AssignmentController;
import aafatlink.application.VolunteerController;
import aafatlink.application.ReportController;
import aafatlink.application.AccessController;
import aafatlink.app.AppConfiguration;
import aafatlink.app.SessionManager;
import aafatlink.app.NavigationPolicy;

/** Loads top-level FXML views and supplies their presentation dependencies. */
public final class ViewRouter {
    private static final String THEME = "/css/aafatlink.css";
    private final Stage stage;
    private final AppConfiguration configuration;
    private final SessionManager sessions;
    private final NavigationPolicy navigationPolicy;
    private final AuthenticationController authentication;
    private final PasswordRecoveryCoordinator passwordRecovery;
    private final DashboardController dashboard;
    private final RequestController requests;
    private final RequestReviewController reviews;
    private final VolunteerController volunteers;
    private final AssignmentController assignments;
    private final ReportController reports;
    private final AccessController access;

    public ViewRouter(Stage stage, AppConfiguration configuration, SessionManager sessions,
            NavigationPolicy navigationPolicy, AuthenticationController authentication,
            PasswordRecoveryCoordinator passwordRecovery, RequestController requests,
            RequestReviewController reviews, VolunteerController volunteers,
            AssignmentController assignments, ReportController reports, AccessController access, DashboardController dashboard) {
        this.stage = Objects.requireNonNull(stage, "stage");
        this.configuration = Objects.requireNonNull(configuration, "configuration");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.navigationPolicy = Objects.requireNonNull(navigationPolicy, "navigationPolicy");
        this.authentication = authentication;
        this.passwordRecovery = passwordRecovery;
        this.requests = requests;
        this.reviews = reviews;
        this.volunteers = volunteers;
        this.assignments = assignments;
        this.reports = reports;
        this.access = access;
        this.dashboard = dashboard;
    }

    public void showLogin() {
        sessions.logout();
        show("/fxml/login-view.fxml", 1_180, 760);
    }

    public void showShell() {
        if (sessions.currentUser().isEmpty()) {
            showLogin();
            return;
        }
        show("/fxml/app-shell.fxml", 1_280, 700);
    }

    public void showRegistration() {
        if (authentication == null) {
            showLogin();
            return;
        }
        show("/fxml/registration-view.fxml", 1_180, 780);
    }

    public void showPasswordRecovery() {
        if (passwordRecovery == null) {
            showLogin();
            return;
        }
        show("/fxml/password-recovery-view.fxml", 1_180, 780);
    }

    private void show(String resourcePath, double width, double height) {
        URL resource = ViewRouter.class.getResource(resourcePath);
        if (resource == null) {
            throw new IllegalStateException("Missing view resource: " + resourcePath);
        }
        FXMLLoader loader = new FXMLLoader(resource);
        loader.setControllerFactory(this::createController);
        try {
            Parent root = loader.load();
            Scene scene = new Scene(root, width, height);
            URL stylesheet = ViewRouter.class.getResource(THEME);
            if (stylesheet == null) {
                throw new IllegalStateException("Missing theme resource: " + THEME);
            }
            scene.getStylesheets().add(stylesheet.toExternalForm());
            stage.setScene(scene);
            stage.centerOnScreen();
            stage.show();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load view: " + resourcePath, exception);
        }
    }

    private Object createController(Class<?> type) {
        if (type == LoginViewController.class) {
            return new LoginViewController(this, configuration, authentication);
        }
        if (type == AppShellController.class) {
            return new AppShellController(this, sessions, navigationPolicy, authentication, requests, reviews,
                    volunteers, assignments, reports, access, dashboard);
        }
        if (type == RegistrationViewController.class) {
            return new RegistrationViewController(this, authentication);
        }
        if (type == PasswordRecoveryViewController.class) {
            return new PasswordRecoveryViewController(this, passwordRecovery);
        }
        throw new IllegalArgumentException("Unsupported FXML controller: " + type.getName());
    }
}
