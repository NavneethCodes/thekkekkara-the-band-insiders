package com.thekkekkara.insiders.identity.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.thekkekkara.insiders.identity.domain.Band;
import com.thekkekkara.insiders.identity.domain.AuditAction;
import com.thekkekkara.insiders.identity.entity.BandEntity;
import com.thekkekkara.insiders.identity.entity.RoleEntity;
import com.thekkekkara.insiders.identity.exception.ResourceNotFoundException;
import com.thekkekkara.insiders.identity.exception.ConflictException;
import com.thekkekkara.insiders.identity.repository.BandRepository;
import com.thekkekkara.insiders.identity.repository.RoleRepository;
import com.thekkekkara.insiders.identity.repository.mapper.BandRowMapper;
import com.thekkekkara.insiders.identity.service.BandService;
import com.thekkekkara.insiders.identity.service.AuthorizationService;
import com.thekkekkara.insiders.identity.service.IdentityAuditService;

@Service
public class BandServiceImpl implements BandService {

    private final BandRepository repository;
    private final BandRowMapper bandMapper;
    private final AuthorizationService authorizationService;
    private final RoleRepository roleRepository;
    private final IdentityAuditService auditService;

    public BandServiceImpl(
            BandRepository repository,
            BandRowMapper bandMapper,
            AuthorizationService authorizationService,
            RoleRepository roleRepository,
            IdentityAuditService auditService) {
        this.repository = repository;
        this.bandMapper = bandMapper;
        this.authorizationService = authorizationService;
        this.roleRepository = roleRepository;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public Band createBand(Band band) {

        this.authorizationService.requirePlatformAdmin();

        if (doesBandExistByBandName(band.getBandNameString())) {
            throw new ConflictException("Band already exists.");
        }

        Band newBand = new Band(
                null,
                band.getBandNameString(),
                band.getBandDescriptionString(),
                null,
                null);

        BandEntity entity = this.bandMapper.toEntity(newBand);

        BandEntity savedEntity = this.repository.save(entity);

        this.roleRepository.save(new RoleEntity(null, savedEntity.getBandIdLong(), "OWNER", "Band Owner", null, null));
        this.roleRepository.save(new RoleEntity(null, savedEntity.getBandIdLong(), "MANAGER", "Band Manager", null, null));
        this.roleRepository.save(new RoleEntity(null, savedEntity.getBandIdLong(), "MEMBER", "Band Member", null, null));
        this.auditService.record(AuditAction.BAND_CREATED, savedEntity.getBandIdLong(), savedEntity.getBandIdLong(), null, null);

        return this.bandMapper.toDomain(savedEntity);
    }

    @Override
    public boolean doesBandExistByBandName(String bandNameString) {
        return this.repository.existsByBandName(bandNameString);
    }

    @Override
    public Band getBandById(Long bandIdLong) {

        this.authorizationService.requireBandMembership(bandIdLong);

        return this.repository.findById(bandIdLong)
                .map(this.bandMapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Band not found with ID: " + bandIdLong));
    }

    @Override
    public Band getBandByName(String bandNameString) {

        this.authorizationService.requirePlatformAdmin();

        return this.repository.findByBandName(bandNameString)
                .map(this.bandMapper::toDomain)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Band not found with the name: " + bandNameString));
    }

    @Override
    @Transactional
    public Band updateBand(Band band) {

        if (band.getBandIdLong() == null) {
            throw new IllegalArgumentException(
                    "Band ID must be provided for update.");
        }

        this.authorizationService.requireBandOwnerOrManager(band.getBandIdLong());

        if (!this.repository.lockById(band.getBandIdLong())) {
            throw new ResourceNotFoundException("Band not found.");
        }
        this.authorizationService.requireBandOwnerOrManager(band.getBandIdLong());

        this.getBandById(band.getBandIdLong());

        BandEntity entity = this.bandMapper.toEntity(band);

        BandEntity updatedEntity = this.repository.update(entity);
        this.auditService.record(AuditAction.BAND_UPDATED, band.getBandIdLong(), band.getBandIdLong(), null, null);

        return this.bandMapper.toDomain(updatedEntity);
    }

    @Override
    @Transactional
    public void deleteBandById(Long bandIdLong) {

        this.authorizationService.requirePlatformAdmin();

        if (!this.repository.lockById(bandIdLong)) {
            throw new ResourceNotFoundException("Band not found.");
        }
        this.authorizationService.requirePlatformAdmin();

        this.getBandById(bandIdLong);

        // Never implicitly remove performers or ownership during a band deletion.
        if (this.repository.hasMemberships(bandIdLong)) {
            throw new ConflictException("A band with memberships cannot be deleted.");
        }
        this.roleRepository.deleteByBandId(bandIdLong);

        this.repository.deleteById(bandIdLong);
        this.auditService.record(AuditAction.BAND_DELETED, bandIdLong, bandIdLong, null, null);
    }
}
