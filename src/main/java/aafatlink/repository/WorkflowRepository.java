package aafatlink.repository;

import aafatlink.application.DashboardEntry;
import aafatlink.domain.account.UserRole;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import aafatlink.domain.auth.AuthSession;
import aafatlink.domain.assignment.AssignmentContext;
import aafatlink.domain.assignment.AssignmentCreationResult;
import aafatlink.domain.assignment.AssignmentFilter;
import aafatlink.domain.assignment.AssignmentResponseResult;
import aafatlink.domain.assignment.ReassignmentResult;
import aafatlink.domain.assignment.ClosureReview;
import aafatlink.domain.assignment.ClosureReviewResult;
import aafatlink.domain.assignment.ProgressUpdate;
import aafatlink.domain.assignment.ProgressUpdateResult;
import aafatlink.domain.assignment.TaskCompletion;
import aafatlink.domain.assignment.TaskCompletionResult;
import aafatlink.domain.assignment.TaskContext;
import aafatlink.domain.request.AssistanceRequest;
import aafatlink.domain.request.AssistanceRequestDraft;
import aafatlink.domain.request.DisasterType;
import aafatlink.domain.request.PriorityAssessment;
import aafatlink.domain.request.RequestSubmissionResult;
import aafatlink.domain.request.PriorityAssessmentResult;
import aafatlink.domain.request.RequestReviewResult;
import aafatlink.domain.request.RequestReviewDetails;
import aafatlink.domain.request.RequesterContact;
import aafatlink.domain.request.VerificationRecord;
import aafatlink.domain.evidence.EvidenceAttachment;

/** Persistence boundary shared by the GRASP workflow controllers. */
public interface WorkflowRepository {
    List<DashboardEntry> dashboard(AuthSession session, UserRole role);
    java.net.URI evidenceLink(AuthSession session, UUID evidenceId);
    List<String> reassignmentNotices(AuthSession session);

    default List<DisasterType> findActiveDisasterTypes(AuthSession session) {
        return List.of(DisasterType.values());
    }

    boolean hasActiveAssignment(AuthSession session, UUID accountId);
    void beginRequestOperation(AuthSession session, UUID operationId, String operationType);

    void registerStagedEvidence(AuthSession session, UUID evidenceId, UUID operationId,
            String objectPath, EvidenceAttachment evidence);

    Optional<RequestSubmissionResult> reconcileRequestOperation(AuthSession session, UUID operationId);

    boolean abandonRequestOperation(AuthSession session, UUID operationId);

    RequestSubmissionResult submitRequest(AuthSession session, UUID operationId,
            UUID requesterId, AssistanceRequestDraft draft);

    RequestSubmissionResult recordCoordinatorRequest(AuthSession session, UUID operationId,
            RequesterContact requester, AssistanceRequestDraft draft);

    RequestSubmissionResult resubmitRequest(AuthSession session, UUID operationId,
            UUID requestId, long expectedVersion, AssistanceRequestDraft draft);

    List<AssistanceRequest> findRequestsByRequester(AuthSession session, UUID requesterId);

    Optional<AssistanceRequest> findRequestForRequester(AuthSession session, UUID requestId, UUID requesterId);

    List<AssistanceRequest> findPendingVerificationRequests(AuthSession session);

    List<AssistanceRequest> findPrioritizableRequests(AuthSession session);

    Optional<AssistanceRequest> findRequestForReview(AuthSession session, UUID requestId);

    Optional<RequestReviewDetails> findRequestReviewDetails(AuthSession session, UUID requestId);

    RequestReviewResult saveVerificationAndStatus(AuthSession session, UUID operationId,
            VerificationRecord record, long expectedVersion);

    PriorityAssessmentResult savePriorityAndRequest(AuthSession session, UUID operationId,
            PriorityAssessment assessment, long expectedVersion);

    List<AssignmentContext> findPendingAssignments(AuthSession session, UUID volunteerId);

    Optional<AssignmentContext> findAssignmentContext(AuthSession session, UUID assignmentId);

    AssignmentResponseResult respondToAssignment(AuthSession session, UUID operationId, UUID assignmentId,
            long expectedVersion, boolean accept, String declineReason);

    List<AssistanceRequest> findAssignableRequests(AuthSession session);

    List<AssignmentContext> findActiveAssignmentsForCoordinator(AuthSession session);

    AssignmentCreationResult assignVolunteer(AuthSession session, UUID operationId, AssistanceRequest request,
            UUID volunteerId, AssignmentFilter filter);

    ReassignmentResult reassignVolunteer(AuthSession session, UUID operationId, UUID assignmentId,
            long expectedAssignmentVersion, String reason);

    List<TaskContext> findActiveTasks(AuthSession session, UUID volunteerId);

    Optional<TaskContext> findTaskContext(AuthSession session, UUID assignmentId);

    ProgressUpdateResult saveProgressAndStatus(AuthSession session, UUID operationId, ProgressUpdate update,
            UUID requestId, long expectedAssignmentVersion, long expectedRequestVersion);

    Optional<ProgressUpdateResult> reconcileProgressOperation(AuthSession session, UUID operationId);

    void beginTaskOperation(AuthSession session, UUID operationId, String operationType);

    TaskCompletionResult saveCompletionAndStatus(AuthSession session, UUID operationId,
            TaskCompletion completion, UUID requestId, long expectedAssignmentVersion, long expectedRequestVersion);

    Optional<TaskCompletionResult> reconcileTaskCompletion(AuthSession session, UUID operationId);

    boolean abandonTaskOperation(AuthSession session, UUID operationId);

    List<TaskContext> findRequestsAwaitingClosure(AuthSession session);

    Optional<TaskContext> findClosureContext(AuthSession session, UUID requestId);

    ClosureReviewResult saveClosureAndStatus(AuthSession session, UUID operationId, ClosureReview review,
            long expectedAssignmentVersion, long expectedRequestVersion);

    Optional<ClosureReviewResult> reconcileClosureOperation(AuthSession session, UUID operationId);
}
