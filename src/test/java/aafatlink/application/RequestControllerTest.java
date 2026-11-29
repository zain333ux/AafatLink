package aafatlink.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import aafatlink.domain.auth.AuthSession;
import aafatlink.domain.assignment.AssignmentContext;
import aafatlink.domain.assignment.AssignmentResponseResult;
import aafatlink.domain.request.AssistanceRequest;
import aafatlink.domain.request.AssistanceRequestDraft;
import aafatlink.domain.request.DisasterType;
import aafatlink.domain.request.RequestStatus;
import aafatlink.domain.request.RequesterContact;
import aafatlink.domain.request.RequestSubmissionResult;
import aafatlink.domain.request.PriorityAssessmentResult;
import aafatlink.domain.request.RequestPriority;
import aafatlink.domain.request.RequestReviewResult;
import aafatlink.domain.request.VerificationDecision;
import aafatlink.repository.WorkflowRepository;
import aafatlink.repository.RepositoryException;
import aafatlink.domain.evidence.EvidenceAttachment;
import aafatlink.service.EvidenceStorage;

class RequestControllerTest {
    private final UUID userId = UUID.randomUUID();
    private final AuthSession session = new AuthSession(userId, "requester@example.com", "access", "refresh",
            Instant.now().plusSeconds(3600));
    private final AssistanceRequestDraft draft = new AssistanceRequestDraft(DisasterType.FLOOD, null,
            "Sector G-10, Islamabad", "Water entered the ground floor.",
            "Evacuation and drinking water", "Four adults and two children");

    @Test
    void submitsThroughWorkflowRepositoryWithAuthenticatedIdentity() {
        FakeWorkflowRepository repository = new FakeWorkflowRepository();
        RequestController controller = new RequestController(repository);

        RequestSubmissionResult result = controller.submitRequest(session, draft);

        assertEquals(userId, repository.requesterId);
        assertSame(draft, repository.submittedDraft);
        assertEquals(RequestStatus.PENDING_VERIFICATION, result.status());
    }

    @Test
    void coordinatorRecordsCallerIdentitySeparatelyFromAuthenticatedRecorder() {
        FakeWorkflowRepository repository = new FakeWorkflowRepository();
        RequestController controller = new RequestController(repository);

        controller.recordCoordinatorRequest(session, "Ayesha Khan", "+92 300 7654321", draft);

        assertEquals("Ayesha Khan", repository.requesterName);
        assertEquals("+92 300 7654321", repository.requesterContact);
        assertSame(draft, repository.submittedDraft);
    }

    @Test
    void requesterQueriesAreScopedByAuthenticatedIdentity() {
        FakeWorkflowRepository repository = new FakeWorkflowRepository();
        RequestController controller = new RequestController(repository);

        controller.getMyRequests(session);
        controller.getRequestDetails(session, UUID.randomUUID());

        assertEquals(userId, repository.requesterId);
    }

    @Test
    void resubmissionKeepsTheExistingRequestIdentity() {
        FakeWorkflowRepository repository = new FakeWorkflowRepository();
        RequestController controller = new RequestController(repository);
        UUID requestId = UUID.randomUUID();

        RequestSubmissionResult result = controller.resubmitRequest(session, requestId, 3, draft);

        assertEquals(requestId, result.requestId());
        assertEquals(requestId, repository.resubmittedRequestId);
    }

    @Test
    void committedEvidenceSubmissionIsRecoveredWithoutDeletingItsObject() {
        FakeWorkflowRepository repository = new FakeWorkflowRepository();
        FakeEvidenceStorage storage = new FakeEvidenceStorage();
        RequestController controller = new RequestController(repository, storage);
        EvidenceAttachment evidence = new EvidenceAttachment(java.nio.file.Path.of("evidence.pdf"),
                "application/pdf", 512);
        repository.failSubmission = true;
        repository.reconciledResult = new RequestSubmissionResult(
                UUID.randomUUID(), RequestStatus.PENDING_VERIFICATION, false, 1);

        RequestSubmissionResult result = controller.submitRequest(session, draft, evidence);

        assertSame(repository.reconciledResult, result);
        assertEquals(0, storage.deleteCount);
        assertEquals(repository.operationId, storage.operationId);
    }

    @Test
    void uncommittedEvidenceIsDeletedOnlyAfterOperationIsAbandoned() {
        FakeWorkflowRepository repository = new FakeWorkflowRepository();
        FakeEvidenceStorage storage = new FakeEvidenceStorage();
        RequestController controller = new RequestController(repository, storage);
        EvidenceAttachment evidence = new EvidenceAttachment(java.nio.file.Path.of("evidence.pdf"),
                "application/pdf", 512);
        repository.failSubmission = true;
        repository.abandoned = true;

        assertThrows(RepositoryException.class, () -> controller.submitRequest(session, draft, evidence));

        assertEquals(1, storage.deleteCount);
        assertEquals("request-evidence/" + userId + "/object.pdf", storage.deletedPath);
    }

    @Test
    void evidenceResubmissionKeepsExistingRequestIdentity() {
        FakeWorkflowRepository repository = new FakeWorkflowRepository();
        FakeEvidenceStorage storage = new FakeEvidenceStorage();
        RequestController controller = new RequestController(repository, storage);
        UUID requestId = UUID.randomUUID();
        EvidenceAttachment evidence = new EvidenceAttachment(java.nio.file.Path.of("evidence.pdf"),
                "application/pdf", 512);

        RequestSubmissionResult result = controller.resubmitRequest(session, requestId, 4, draft, evidence);

        assertEquals(requestId, result.requestId());
        assertEquals(requestId, repository.resubmittedRequestId);
    }

    private static final class FakeWorkflowRepository extends aafatlink.repository.WorkflowRepositoryStub {
        private UUID requesterId;
        private AssistanceRequestDraft submittedDraft;
        private UUID resubmittedRequestId;
        private UUID operationId;
        private boolean failSubmission;
        private RequestSubmissionResult reconciledResult;
        private boolean abandoned;
        private String requesterName;
        private String requesterContact;

        @Override
        public void beginRequestOperation(AuthSession session, UUID operationId, String operationType) {
            this.operationId = operationId;
        }

        @Override
        public void registerStagedEvidence(AuthSession session, UUID evidenceId, UUID operationId,
                String objectPath, EvidenceAttachment evidence) {
        }

        @Override
        public Optional<RequestSubmissionResult> reconcileRequestOperation(AuthSession session, UUID operationId) {
            return Optional.ofNullable(reconciledResult);
        }

        @Override
        public boolean abandonRequestOperation(AuthSession session, UUID operationId) {
            return abandoned;
        }

        @Override
        public RequestSubmissionResult submitRequest(AuthSession session, UUID operationId, UUID requesterId,
                AssistanceRequestDraft draft) {
            this.requesterId = requesterId;
            this.submittedDraft = draft;
            this.operationId = operationId;
            if (failSubmission) {
                throw new RepositoryException("Connection lost after submission.");
            }
            return new RequestSubmissionResult(UUID.randomUUID(), RequestStatus.PENDING_VERIFICATION, false, 0);
        }

        @Override
        public RequestSubmissionResult recordCoordinatorRequest(AuthSession session, UUID operationId,
                RequesterContact requester, AssistanceRequestDraft draft) {
            this.requesterName = requester.name();
            this.requesterContact = requester.contactNumber();
            this.submittedDraft = draft;
            return new RequestSubmissionResult(UUID.randomUUID(), RequestStatus.PENDING_VERIFICATION, false, 0);
        }

        @Override
        public List<AssistanceRequest> findRequestsByRequester(AuthSession session, UUID requesterId) {
            this.requesterId = requesterId;
            return List.of();
        }

        @Override
        public RequestSubmissionResult resubmitRequest(AuthSession session, UUID operationId, UUID requestId,
                long expectedVersion, AssistanceRequestDraft draft) {
            resubmittedRequestId = requestId;
            return new RequestSubmissionResult(requestId, RequestStatus.PENDING_VERIFICATION, false, 0);
        }

        @Override
        public Optional<AssistanceRequest> findRequestForRequester(AuthSession session, UUID requestId,
                UUID requesterId) {
            this.requesterId = requesterId;
            return Optional.empty();
        }

        @Override
        public List<AssistanceRequest> findPendingVerificationRequests(AuthSession session) {
            return List.of();
        }

        @Override
        public List<AssistanceRequest> findPrioritizableRequests(AuthSession session) {
            return List.of();
        }

        @Override
        public Optional<AssistanceRequest> findRequestForReview(AuthSession session, UUID requestId) {
            return Optional.empty();
        }

        @Override public List<AssignmentContext> findPendingAssignments(AuthSession session, UUID volunteerId) { return List.of(); }
        @Override public Optional<AssignmentContext> findAssignmentContext(AuthSession session, UUID assignmentId) { return Optional.empty(); }
        @Override public AssignmentResponseResult respondToAssignment(AuthSession session, UUID operationId, UUID assignmentId, long expectedVersion, boolean accept, String declineReason) { throw new UnsupportedOperationException(); }
        @Override public List<AssistanceRequest> findAssignableRequests(AuthSession session) { return List.of(); }
        @Override public List<AssignmentContext> findActiveAssignmentsForCoordinator(AuthSession session) { return List.of(); }
        @Override public aafatlink.domain.assignment.AssignmentCreationResult assignVolunteer(AuthSession session, UUID operationId, AssistanceRequest request, UUID volunteerId, aafatlink.domain.assignment.AssignmentFilter filter) { throw new UnsupportedOperationException(); }
        @Override public aafatlink.domain.assignment.ReassignmentResult reassignVolunteer(AuthSession session, UUID operationId, UUID assignmentId, long expectedAssignmentVersion, String reason) { throw new UnsupportedOperationException(); }

        @Override
        public RequestReviewResult saveVerificationAndStatus(AuthSession session, UUID operationId,
                aafatlink.domain.request.VerificationRecord record, long expectedVersion) {
            throw new UnsupportedOperationException();
        }

        @Override
        public PriorityAssessmentResult savePriorityAndRequest(AuthSession session, UUID operationId,
                aafatlink.domain.request.PriorityAssessment assessment, long expectedVersion) {
            throw new UnsupportedOperationException();
        }
    }

    private final class FakeEvidenceStorage implements EvidenceStorage {
        private int deleteCount;
        private UUID operationId;
        private String deletedPath;

        @Override
        public String upload(AuthSession session, UUID operationId, EvidenceAttachment evidence) {
            this.operationId = operationId;
            return "request-evidence/" + userId + "/object.pdf";
        }

        @Override
        public void delete(AuthSession session, String objectPath) {
            deleteCount++;
            deletedPath = objectPath;
        }
    }
}
