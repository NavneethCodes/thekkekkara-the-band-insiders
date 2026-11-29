package com.thekkekkara.insiders.identity.service.impl;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.thekkekkara.insiders.identity.domain.AuditAction;
import com.thekkekkara.insiders.identity.service.AuthorizationService;
import com.thekkekkara.insiders.identity.service.IdentityAuditService;

@Service
public class IdentityAuditServiceImpl implements IdentityAuditService {
    private final NamedParameterJdbcTemplate jdbcTemplate;
    private final AuthorizationService authorizationService;

    public IdentityAuditServiceImpl(NamedParameterJdbcTemplate jdbcTemplate, AuthorizationService authorizationService) {
        this.jdbcTemplate = jdbcTemplate;
        this.authorizationService = authorizationService;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditAction action, Long targetId, Long bandId, Long relatedUserId, Long roleId) {
        String sql = """
                INSERT INTO identity_audit_events (actor_user_id, action, target_id, band_id, related_user_id, role_id)
                VALUES (:actorId, :action, :targetId, :bandId, :relatedUserId, :roleId)
                """;
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("actorId", authorizationService.getAuthenticatedUserId())
                .addValue("action", action.name()).addValue("targetId", targetId)
                .addValue("bandId", bandId).addValue("relatedUserId", relatedUserId).addValue("roleId", roleId);
        if (jdbcTemplate.update(sql, parameters) != 1) throw new IllegalStateException("Could not record identity audit event.");
    }
}
