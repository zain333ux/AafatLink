package aafatlink.service;

import java.util.UUID;

import aafatlink.domain.evidence.EvidenceAttachment;
import aafatlink.domain.auth.AuthSession;

/** Stores private request evidence independently from the PostgreSQL transaction. */
public interface EvidenceStorage {
    String upload(AuthSession session, UUID operationId, EvidenceAttachment evidence);

    void delete(AuthSession session, String objectPath);
}
