package aafatlink.application;

import java.util.List;
import java.util.Objects;
import aafatlink.domain.account.UserRole;
import aafatlink.domain.auth.AuthSession;
import aafatlink.repository.WorkflowRepository;

public final class DashboardController {
    private final WorkflowRepository workflows;

    public DashboardController(WorkflowRepository workflows) {
        this.workflows = Objects.requireNonNull(workflows);
    }

    public List<DashboardEntry> load(AuthSession session, UserRole role) {
        return workflows.dashboard(session, role);
    }
}
