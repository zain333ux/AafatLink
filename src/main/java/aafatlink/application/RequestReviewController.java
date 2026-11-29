package aafatlink.application;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import aafatlink.domain.auth.AuthSession;
import aafatlink.domain.assignment.ClosureDecision;
import aafatlink.domain.assignment.ClosureReview;
import aafatlink.domain.assignment.ClosureReviewResult;
import aafatlink.domain.assignment.TaskContext;
import aafatlink.domain.request.AssistanceRequest;
import aafatlink.domain.request.PriorityAssessment;
import aafatlink.domain.request.PriorityAssessmentResult;
import aafatlink.domain.request.RequestPriority;
import aafatlink.domain.request.RequestStatus;
import aafatlink.domain.request.RequestReviewResult;
import aafatlink.domain.request.RequestReviewDetails;
import aafatlink.domain.request.VerificationDecision;
import aafatlink.domain.request.VerificationRecord;
import aafatlink.repository.WorkflowRepository;
import aafatlink.service.PriorityAssessmentService;

/** GRASP application controller for UC03 request verification and UC04 prioritization. */
public final class RequestReviewController {
    private final WorkflowRepository workflows;
    private final PriorityAssessmentService priorities;
    private final Clock clock;

    public RequestReviewController(WorkflowRepository workflows, PriorityAssessmentService priorities, Clock clock) {
        this.workflows = Objects.requireNonNull(workflows, "workflows");
        this.priorities = Objects.requireNonNull(priorities, "priorities");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public java.net.URI evidenceLink(AuthSession session, UUID evidenceId) {
        return workflows.evidenceLink(session, evidenceId);
    }

    public List<AssistanceRequest> loadVerificationQueue(AuthSession session) {
        return workflows.findPendingVerificationRequests(Objects.requireNonNull(session, "session"));
    }

    public List<AssistanceRequest> loadPriorityQueue(AuthSession session) {
        return workflows.findPrioritizableRequests(Objects.requireNonNull(session, "session"));
    }

    public Optional<AssistanceRequest> getRequestForReview(AuthSession session, UUID requestId) {
        return workflows.findRequestForReview(Objects.requireNonNull(session, "session"),
                Objects.requireNonNull(requestId, "requestId"));
    }

    public Optional<RequestReviewDetails> getRequestReviewDetails(AuthSession session, UUID requestId) {
        return workflows.findRequestReviewDetails(Objects.requireNonNull(session, "session"),
                Objects.requireNonNull(requestId, "requestId"));
    }

    public RequestReviewResult verify(AuthSession session, AssistanceRequest request) {
        return decide(session, request, VerificationDecision.VERIFIED, null);
    }

    public RequestReviewResult reject(AuthSession session, AssistanceRequest request, String reason) {
        return decide(session, request, VerificationDecision.REJECTED, reason);
    }

    public RequestReviewResult requestAdditionalInformation(AuthSession session, AssistanceRequest request,
            String reason) {
        return decide(session, request, VerificationDecision.ADDITIONAL_INFORMATION_REQUIRED, reason);
    }

    public RequestPriority suggestPriority(AssistanceRequest request) {
        return priorities.suggestPriority(Objects.requireNonNull(request, "request"), clock.instant());
    }

    public PriorityAssessmentResult setPriority(AuthSession session, AssistanceRequest request,
            RequestPriority selected, String justification) {
        Objects.requireNonNull(session, "session");
        Objects.requireNonNull(request, "request");
        if (!request.canBePrioritized()) {
            throw new IllegalArgumentException("This request cannot be prioritized in its current status.");
        }
        RequestPriority suggested = suggestPriority(request);
        PriorityAssessment assessment = new PriorityAssessment(UUID.randomUUID(), request.id(), session.userId(),
                Objects.requireNonNull(selected, "selected"), suggested, justification, clock.instant());
        return workflows.savePriorityAndRequest(session, UUID.randomUUID(), assessment, request.version());
    }

    public List<TaskContext> loadClosureQueue(AuthSession session) {
        return workflows.findRequestsAwaitingClosure(Objects.requireNonNull(session, "session"));
    }

    public Optional<TaskContext> getClosureDetails(AuthSession session, UUID requestId) {
        return workflows.findClosureContext(Objects.requireNonNull(session, "session"),
                Objects.requireNonNull(requestId, "requestId"));
    }

    public ClosureReviewResult approveClosure(AuthSession session, TaskContext context, String remarks) {
        return reviewClosure(session, context, ClosureDecision.APPROVED, remarks);
    }

    public ClosureReviewResult returnForRework(AuthSession session, TaskContext context, String reason) {
        return reviewClosure(session, context, ClosureDecision.RETURNED_FOR_REWORK, reason);
    }

    private ClosureReviewResult reviewClosure(AuthSession session, TaskContext context,
            ClosureDecision decision, String remarks) {
        Objects.requireNonNull(session, "session");
        Objects.requireNonNull(context, "context");
        if (!context.assignmentContext().request().canBeClosed()
                || !context.assignmentContext().assignment().canBeClosed()
                || context.completionDetails().isEmpty()) {
            throw new IllegalStateException("This request is no longer ready for closure review.");
        }
        ClosureReview review = new ClosureReview(UUID.randomUUID(),
                context.assignmentContext().request().id(), context.assignmentContext().assignment().id(),
                session.userId(), decision, remarks, clock.instant());
        if (decision == ClosureDecision.APPROVED) {
            context.assignmentContext().assignment().approveClosure();
        } else {
            context.assignmentContext().assignment().returnForRework(remarks);
        }
        UUID operationId = UUID.randomUUID();
        try {
            return workflows.saveClosureAndStatus(session, operationId, review,
                    context.assignmentContext().assignment().version(),
                    context.assignmentContext().request().version());
        } catch (RuntimeException failure) {
            Optional<ClosureReviewResult> committed = workflows.reconcileClosureOperation(session, operationId);
            if (committed.isPresent()) {
                return committed.get();
            }
            throw failure;
        }
    }

    private RequestReviewResult decide(AuthSession session, AssistanceRequest request,
            VerificationDecision decision, String reason) {
        Objects.requireNonNull(session, "session");
        Objects.requireNonNull(request, "request");
        if (!request.canBeVerified() && !(decision == VerificationDecision.ADDITIONAL_INFORMATION_REQUIRED
                && request.status() == RequestStatus.VERIFIED)) {
            throw new IllegalArgumentException("This request is no longer pending verification.");
        }
        VerificationRecord record = new VerificationRecord(UUID.randomUUID(), request.id(), session.userId(),
                decision, reason, clock.instant());
        return workflows.saveVerificationAndStatus(session, UUID.randomUUID(), record, request.version());
    }
}
