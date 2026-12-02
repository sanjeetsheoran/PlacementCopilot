package com.placementcopilot.domain.service;

import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ConflictException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.domain.dto.EnrolledDomainDto;
import com.placementcopilot.domain.dto.UpdateEnrolledDomainsRequest;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.entity.UserDomain;
import com.placementcopilot.domain.repository.DomainRepository;
import com.placementcopilot.domain.repository.UserDomainRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DomainEnrollmentService {

    private final DomainRepository domainRepo;
    private final UserDomainRepository enrollmentRepo;

    public DomainEnrollmentService(DomainRepository domainRepo, UserDomainRepository enrollmentRepo) {
        this.domainRepo = domainRepo;
        this.enrollmentRepo = enrollmentRepo;
    }

    @Transactional
    public void ensureMandatoryDomainsEnrolled(UUID userId) {
        List<Domain> requiredTracks = domainRepo.findAllByMandatoryTrueAndActiveTrue();
        for (Domain track : requiredTracks) {
            if (!enrollmentRepo.existsByUserIdAndDomainId(userId, track.getId())) {
                createEnrollment(userId, track, track.getDefaultReadinessWeight());
            }
        }
    }

    @Transactional
    public List<EnrolledDomainDto> getMyDomains(UUID userId) {
        ensureMandatoryDomainsEnrolled(userId);
        return enrollmentRepo.findActiveByUserId(userId).stream()
                .map(this::toEnrolledDto)
                .toList();
    }

    @Transactional
    public EnrolledDomainDto enrollDomain(UUID userId, UUID domainId, BigDecimal priorityWeight) {
        ensureMandatoryDomainsEnrolled(userId);
        Domain track = domainRepo.findById(domainId)
                .filter(Domain::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Active domain not found"));

        if (enrollmentRepo.existsByUserIdAndDomainId(userId, domainId)) {
            throw new ConflictException("DUPLICATE_DOMAIN_ENROLLMENT", "Domain is already enrolled");
        }

        BigDecimal effectiveWeight = priorityWeight != null ? priorityWeight : track.getDefaultReadinessWeight();
        return toEnrolledDto(createEnrollment(userId, track, effectiveWeight));
    }

    @Transactional
    public void removeDomain(UUID userId, UUID domainId) {
        Domain track = domainRepo.findById(domainId)
                .orElseThrow(() -> new ResourceNotFoundException("Domain not found"));
        if (track.isMandatory()) {
            throw new BadRequestException("MANDATORY_DOMAIN_LOCKED", "Common Foundation cannot be removed");
        }

        UserDomain existing = enrollmentRepo.findByUserIdAndDomainId(userId, domainId)
                .orElseThrow(() -> new ResourceNotFoundException("Domain enrollment not found"));
        enrollmentRepo.delete(existing);
    }

    @Transactional
    public List<EnrolledDomainDto> replaceMyDomains(UUID userId, UpdateEnrolledDomainsRequest request) {
        ensureMandatoryDomainsEnrolled(userId);

        Set<UUID> uniqueIds = new HashSet<>();
        Map<UUID, Domain> domainMap = new HashMap<>();
        Map<UUID, BigDecimal> weightMap = new HashMap<>();

        for (UpdateEnrolledDomainsRequest.DomainSelectionItem item : request.domains()) {
            if (!uniqueIds.add(item.domainId())) {
                throw new BadRequestException("DUPLICATE_DOMAIN_SELECTION", "Duplicate domain ID in selection");
            }
            Domain track = domainRepo.findById(item.domainId())
                    .filter(Domain::isActive)
                    .orElseThrow(() -> new ResourceNotFoundException("Active domain not found"));
            domainMap.put(track.getId(), track);
            weightMap.put(
                    track.getId(),
                    item.priorityWeight() != null ? item.priorityWeight() : track.getDefaultReadinessWeight()
            );
        }

        for (Domain mandatory : domainRepo.findAllByMandatoryTrueAndActiveTrue()) {
            domainMap.putIfAbsent(mandatory.getId(), mandatory);
            weightMap.putIfAbsent(mandatory.getId(), mandatory.getDefaultReadinessWeight());
        }

        List<UserDomain> currentRows = enrollmentRepo.findByUserId(userId);
        Map<UUID, UserDomain> currentByDomain = new HashMap<>();
        for (UserDomain row : currentRows) {
            UUID dId = row.getDomain().getId();
            currentByDomain.put(dId, row);
            if (!weightMap.containsKey(dId) && !row.getDomain().isMandatory()) {
                enrollmentRepo.delete(row);
            }
        }

        for (Map.Entry<UUID, BigDecimal> entry : weightMap.entrySet()) {
            UserDomain existing = currentByDomain.get(entry.getKey());
            if (existing != null) {
                existing.setPriorityWeight(entry.getValue());
                enrollmentRepo.save(existing);
            } else {
                createEnrollment(userId, domainMap.get(entry.getKey()), entry.getValue());
            }
        }

        return enrollmentRepo.findActiveByUserId(userId).stream()
                .map(this::toEnrolledDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserDomain> getActiveUserDomainEntities(UUID userId) {
        return enrollmentRepo.findActiveByUserId(userId);
    }

    private UserDomain createEnrollment(UUID userId, Domain domain, BigDecimal weight) {
        UserDomain enrollment = new UserDomain();
        enrollment.setUserId(userId);
        enrollment.setDomain(domain);
        enrollment.setPriorityWeight(weight);
        enrollment.setEnrolledAt(Instant.now());
        return enrollmentRepo.save(enrollment);
    }

    private EnrolledDomainDto toEnrolledDto(UserDomain row) {
        Domain d = row.getDomain();
        return new EnrolledDomainDto(
                d.getId(),
                d.getSlug(),
                d.getName(),
                d.getDescription(),
                d.isMandatory(),
                row.getPriorityWeight(),
                BigDecimal.ZERO,
                row.getEnrolledAt()
        );
    }
}
