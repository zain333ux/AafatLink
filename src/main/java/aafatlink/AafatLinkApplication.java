package aafatlink;

import java.util.logging.Level;
import java.util.logging.Logger;

import javafx.application.Application;
import javafx.scene.control.Alert;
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
import aafatlink.app.ConfigurationException;
import aafatlink.app.SessionManager;
import aafatlink.app.NavigationPolicy;
import aafatlink.supabase.SupabaseAccountRepositoryAdapter;
import aafatlink.supabase.SupabaseAuthAdapter;
import aafatlink.supabase.SupabaseEvidenceStorageAdapter;
import aafatlink.supabase.SupabaseWorkflowRepositoryAdapter;
import aafatlink.supabase.SupabaseVolunteerRepositoryAdapter;
import aafatlink.supabase.SupabaseReportRepositoryAdapter;
import aafatlink.supabase.SupabaseUserRepositoryAdapter;
import aafatlink.reporting.ReportStrategyContext;
import aafatlink.service.PriorityAssessmentService;
import java.time.Clock;
import aafatlink.ui.ViewRouter;

/** JavaFX lifecycle entry point for the AafatLink desktop application. */
public final class AafatLinkApplication extends Application {
    private static final Logger LOGGER = Logger.getLogger(AafatLinkApplication.class.getName());

    @Override
    public void start(Stage primaryStage) {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) ->
                LOGGER.log(Level.SEVERE, "Unhandled error on " + thread.getName(), error));
        try {
            AppConfiguration configuration = AppConfiguration.fromEnvironment();
            SessionManager sessions = new SessionManager();
            SupabaseAuthAdapter authClient = configuration.isRemoteConfigured()
                    ? new SupabaseAuthAdapter(configuration.supabaseUrl().orElseThrow(),
                            configuration.publishableKey().orElseThrow())
                    : null;
            AuthenticationController authentication = authClient == null
                    ? null
                    : new AuthenticationController(
                            authClient,
                            new SupabaseAccountRepositoryAdapter(configuration.supabaseUrl().orElseThrow(),
                                    configuration.publishableKey().orElseThrow()),
                            sessions);
            PasswordRecoveryCoordinator passwordRecovery = authClient == null
                    ? null : new PasswordRecoveryCoordinator(authClient);
            SupabaseWorkflowRepositoryAdapter workflows = authClient == null ? null
                    : new SupabaseWorkflowRepositoryAdapter(configuration.supabaseUrl().orElseThrow(),
                            configuration.publishableKey().orElseThrow());
            SupabaseEvidenceStorageAdapter evidenceStorage = workflows == null ? null
                    : new SupabaseEvidenceStorageAdapter(configuration.supabaseUrl().orElseThrow(),
                            configuration.publishableKey().orElseThrow());
            RequestController requests = workflows == null
                    ? null : new RequestController(workflows, evidenceStorage);
            RequestReviewController reviews = workflows == null ? null
                    : new RequestReviewController(workflows, new PriorityAssessmentService(), Clock.systemUTC());
            SupabaseVolunteerRepositoryAdapter volunteerRepository = workflows == null ? null
                    : new SupabaseVolunteerRepositoryAdapter(configuration.supabaseUrl().orElseThrow(),
                            configuration.publishableKey().orElseThrow());
            SupabaseUserRepositoryAdapter userRepository = workflows == null ? null
                    : new SupabaseUserRepositoryAdapter(configuration.supabaseUrl().orElseThrow(),
                            configuration.publishableKey().orElseThrow());
            VolunteerController volunteers = volunteerRepository == null ? null
                    : new VolunteerController(volunteerRepository, userRepository, workflows,
                            Clock.systemUTC(), evidenceStorage);
            AssignmentController assignments = volunteerRepository == null ? null
                    : new AssignmentController(workflows, volunteerRepository);
            ReportController reports = workflows == null ? null
                    : new ReportController(ReportStrategyContext.standard(new SupabaseReportRepositoryAdapter(
                            configuration.supabaseUrl().orElseThrow(), configuration.publishableKey().orElseThrow())));
            AccessController access = workflows == null ? null
                    : new AccessController(userRepository, workflows);
            ViewRouter router = new ViewRouter(primaryStage, configuration, sessions,
                    new NavigationPolicy(), authentication, passwordRecovery, requests, reviews,
                    volunteers, assignments, reports, access, workflows == null ? null : new DashboardController(workflows));
            primaryStage.setTitle("AafatLink");
            primaryStage.setMinWidth(1_020);
            primaryStage.setMinHeight(680);
            router.showLogin();
        } catch (ConfigurationException exception) {
            LOGGER.log(Level.SEVERE, "AafatLink configuration is invalid", exception);
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setHeaderText("AafatLink could not start safely");
            alert.setContentText(exception.getMessage());
            alert.showAndWait();
        }
    }
}
