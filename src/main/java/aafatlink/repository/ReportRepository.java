package aafatlink.repository;

import java.util.List;

import aafatlink.domain.auth.AuthSession;
import aafatlink.reporting.ReportFilters;
import aafatlink.reporting.ReportRow;

/** Read-only Protected Variation boundary for UC11 committed reporting data. */
public interface ReportRepository {
    List<ReportRow> fetchRequestStatus(AuthSession session, ReportFilters filters);
    List<ReportRow> fetchOutstandingRequests(AuthSession session, ReportFilters filters);
    List<ReportRow> fetchVolunteerWorkload(AuthSession session, ReportFilters filters);
    List<ReportRow> fetchResponsePerformance(AuthSession session, ReportFilters filters);
}
