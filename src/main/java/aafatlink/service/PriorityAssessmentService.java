package aafatlink.service;

import java.time.Instant;
import java.util.Objects;

import aafatlink.domain.request.AssistanceRequest;
import aafatlink.domain.request.PriorityAssessment;
import aafatlink.domain.request.RequestPriority;

/** Applies the consistent UC04 suggestion rules while leaving the final decision to the coordinator. */
public final class PriorityAssessmentService {
    public RequestPriority suggestPriority(AssistanceRequest request, Instant assessedAt) {
        return Objects.requireNonNull(request, "request")
                .suggestPriorityLevel(Objects.requireNonNull(assessedAt, "assessedAt"));
    }

    public String validateSelection(RequestPriority suggested, RequestPriority selected, String justification) {
        Objects.requireNonNull(suggested, "suggested");
        Objects.requireNonNull(selected, "selected");
        if (suggested == selected) {
            return null;
        }
        return PriorityAssessment.normalizeOverrideReason(justification);
    }
}
