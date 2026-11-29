package aafatlink.domain.request;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Immutable UC04 assessment that owns override-justification validation. */
public record PriorityAssessment(UUID assessmentId, UUID requestId, UUID assessorId,
        RequestPriority priorityLevel, RequestPriority suggestedLevel,
        String justification, Instant assessedAt) {
    private static final int MIN_OVERRIDE_REASON_LENGTH = 10;
    private static final int MAX_OVERRIDE_REASON_LENGTH = 1000;

    public PriorityAssessment {
        Objects.requireNonNull(assessmentId, "assessmentId");
        Objects.requireNonNull(requestId, "requestId");
        Objects.requireNonNull(assessorId, "assessorId");
        Objects.requireNonNull(priorityLevel, "priorityLevel");
        Objects.requireNonNull(suggestedLevel, "suggestedLevel");
        Objects.requireNonNull(assessedAt, "assessedAt");
        if (priorityLevel == suggestedLevel) {
            justification = null;
        } else {
            justification = normalizeOverrideReason(justification);
        }
    }

    public static String normalizeOverrideReason(String justification) {
        String normalized = justification == null ? "" : justification.trim();
        if (normalized.length() < MIN_OVERRIDE_REASON_LENGTH || normalized.length() > MAX_OVERRIDE_REASON_LENGTH) {
            throw new IllegalArgumentException("Explain the priority override in 10 to 1000 characters.");
        }
        return normalized;
    }

    public boolean requiresJustification() {
        return priorityLevel != suggestedLevel;
    }

    public boolean validateSelection() {
        return !requiresJustification() || justification != null;
    }
}
