package com.thekkekkara.insiders.identity.service.impl;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import com.thekkekkara.insiders.identity.domain.Role;
import com.thekkekkara.insiders.identity.domain.BandRoleTier;
import com.thekkekkara.insiders.identity.domain.AuditAction;
import com.thekkekkara.insiders.identity.entity.RoleEntity;
import com.thekkekkara.insiders.identity.repository.RoleRepository;
import com.thekkekkara.insiders.identity.repository.BandRepository;
import com.thekkekkara.insiders.identity.exception.ResourceNotFoundException;
import com.thekkekkara.insiders.identity.exception.ConflictException;
import com.thekkekkara.insiders.identity.repository.mapper.RoleRowMapper;
import com.thekkekkara.insiders.identity.service.RoleService;
import com.thekkekkara.insiders.identity.service.AuthorizationService;
import com.thekkekkara.insiders.identity.service.IdentityAuditService;

@Service
public class RoleServiceImpl implements RoleService {
    private final RoleRepository repository;
    private final RoleRowMapper mapper;
    private final AuthorizationService authorizationService;
    private final BandRepository bandRepository;
    private final IdentityAuditService auditService;

    public RoleServiceImpl(RoleRepository repository, RoleRowMapper mapper,
            AuthorizationService authorizationService, BandRepository bandRepository, IdentityAuditService auditService) {
        this.repository = repository;
        this.mapper = mapper;
        this.authorizationService = authorizationService;
        this.bandRepository = bandRepository;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public Role createRole(Role role) {
        this.lockBandForRoleManagement(role.getBandIdLong());
        String roleName = this.validateCustomRoleName(role.getRoleNameString());
        if (this.repository.existsByBandIdAndRoleName(role.getBandIdLong(), roleName)) {
            throw new ConflictException("Role already exists for this band.");
        }
        RoleEntity entity = this.mapper.toEntity(new Role(null, role.getBandIdLong(), roleName,
                role.getRoleDescriptionString(), null, null));
        RoleEntity saveEntity = this.repository.save(entity);
        this.auditService.record(AuditAction.ROLE_CREATED, saveEntity.getRoleIdLong(), saveEntity.getBandIdLong(), null, saveEntity.getRoleIdLong());
        return this.mapper.toDomain(saveEntity);
    }

    @Override
    @Transactional
    public Role updateRole(Long bandIdLong, Long roleIdLong, String roleNameString, String roleDescriptionString) {
        this.lockBandForRoleManagement(bandIdLong);
        RoleEntity existing = this.repository.findById(roleIdLong)
                .filter(role -> Objects.equals(role.getBandIdLong(), bandIdLong))
                .orElseThrow(() -> new ResourceNotFoundException("Role not found within the requested band."));

        // System role identity and privilege tiers are not editable through this endpoint.
        this.rejectReservedRole(existing.getRoleNameString());
        String name = this.validateCustomRoleName(roleNameString);
        if (!Objects.equals(existing.getRoleNameString(), name)
                && this.repository.existsByBandIdAndRoleName(bandIdLong, name)) {
            throw new ConflictException("Role already exists for this band.");
        }

        existing.setRoleNameString(name);
        existing.setRoleDescriptionString(roleDescriptionString);
        Role updated = this.repository.update(existing).map(this.mapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found within the requested band."));
        this.auditService.record(AuditAction.ROLE_UPDATED, roleIdLong, bandIdLong, null, roleIdLong);
        return updated;
    }

    @Override
    public Role getRoleById(Long roleIdLong) {

        this.authorizationService.requireActiveUser();
        Role role = this.repository.findById(roleIdLong)
                .map(this.mapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Role not found with id" + roleIdLong));
        this.authorizationService.requireBandMembership(role.getBandIdLong());
        return role;
    }

    @Override
    public List<Role> getRolesByBandId(Long bandIdLong) {

        this.authorizationService.requireBandMembership(bandIdLong);
        this.bandRepository.findById(bandIdLong)
                .orElseThrow(() -> new ResourceNotFoundException("Band not found."));
        return this.repository.findByBandId(bandIdLong)
                .stream()
                .map(this.mapper::toDomain)
                .toList();
    }

    @Override
    public Role getRoleByBandIdAndRoleName(Long bandIdLong, String roleNameString) {
        this.authorizationService.requireBandMembership(bandIdLong);
        return this.repository.findByBandIdAndRoleName(bandIdLong, roleNameString)
                .map(this.mapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Role not found for the band!"));
    }

    @Override
    @Transactional
    public void deleteRole(Long roleIdLong) {
        Role role = this.getRoleById(roleIdLong);
        this.lockBandForRoleManagement(role.getBandIdLong());
        role = this.getRoleById(roleIdLong);
        this.rejectReservedRole(role.getRoleNameString());
        this.repository.deleteById(roleIdLong);
        this.auditService.record(AuditAction.ROLE_DELETED, roleIdLong, role.getBandIdLong(), null, roleIdLong);
    }

    private void rejectReservedRole(String roleNameString) {
        if (BandRoleTier.isReservedName(roleNameString)) {
            throw new AccessDeniedException("Reserved system roles cannot be modified manually.");
        }
    }

    private String validateCustomRoleName(String roleNameString) {
        if (roleNameString == null || roleNameString.isBlank() || roleNameString.strip().length() > 50) {
            throw new IllegalArgumentException("Invalid role name.");
        }
        String name = roleNameString.strip();
        this.rejectReservedRole(name);
        return name;
    }

    private void lockBandForRoleManagement(Long bandIdLong) {
        this.authorizationService.requireBandOwner(bandIdLong);
        if (!this.bandRepository.lockById(bandIdLong)) {
            throw new ResourceNotFoundException("Band not found.");
        }
        this.authorizationService.requireBandOwner(bandIdLong);
    }
}
