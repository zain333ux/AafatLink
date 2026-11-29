package aafatlink.application;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

import aafatlink.domain.auth.AuthSession;
import aafatlink.reporting.GeneratedReport;
import aafatlink.reporting.ReportFilters;
import aafatlink.reporting.ReportStrategyContext;
import aafatlink.reporting.ReportType;

/** GRASP application controller for UC11. */
public final class ReportController {
    private final ReportStrategyContext service;

    public ReportController(ReportStrategyContext service) {
        this.service = Objects.requireNonNull(service, "service");
    }

    public List<ReportType> getReportOptions() {
        return List.of(ReportType.values());
    }

    public GeneratedReport generateReport(AuthSession session, ReportType type, ReportFilters filters) {
        return service.generateReport(session, type, filters);
    }

    public void exportReportToCsv(GeneratedReport report, Path destination) {
        service.exportCsv(report, destination);
    }
}
