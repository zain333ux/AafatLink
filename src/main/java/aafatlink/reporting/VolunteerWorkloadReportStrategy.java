package aafatlink.reporting;

import java.time.Clock;
import java.util.List;
import java.util.Map;

import aafatlink.domain.auth.AuthSession;
import aafatlink.repository.ReportRepository;

public final class VolunteerWorkloadReportStrategy extends ReportStrategyTemplateMethod {
    public VolunteerWorkloadReportStrategy(Clock clock) {
        super(ReportType.VOLUNTEER_WORKLOAD,
                List.of("Volunteer", "Assignments", "Active", "Completed"), clock);
    }

    @Override protected List<ReportRow> fetch(AuthSession session, ReportFilters filters, ReportRepository repo) {
        return repo.fetchVolunteerWorkload(session, filters);
    }

    @Override protected Map<String, String> summarize(List<ReportRow> rows) {
        return Map.of("Total assignments", Long.toString(sum(rows, "Assignments")),
                "Completed assignments", Long.toString(sum(rows, "Completed")));
    }
}
