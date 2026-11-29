package com.thekkekkara.insiders.identity.service;

import com.thekkekkara.insiders.identity.domain.AuditAction;

public interface IdentityAuditService {
    void record(AuditAction action, Long targetId, Long bandId, Long relatedUserId, Long roleId);
}
