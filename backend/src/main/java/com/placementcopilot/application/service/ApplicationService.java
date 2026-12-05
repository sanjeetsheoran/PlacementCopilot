package com.placementcopilot.application.service;

import com.placementcopilot.application.dto.ApplicationDetailDto;
import com.placementcopilot.application.dto.ApplicationEventDto;
import com.placementcopilot.application.dto.ApplicationSummaryDto;
import com.placementcopilot.application.dto.CreateApplicationRequest;
import com.placementcopilot.application.dto.MoveApplicationStageRequest;
import com.placementcopilot.application.dto.UpdateApplicationRequest;
import com.placementcopilot.application.entity.ApplicationEvent;
import com.placementcopilot.application.entity.JobApplication;
import com.placementcopilot.application.repository.ApplicationEventRepository;
import com.placementcopilot.application.repository.JobApplicationRepository;
import com.placementcopilot.common.exception.BadRequestException;
import com.placementcopilot.common.exception.ResourceNotFoundException;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.domain.service.DomainCatalogService;
import com.placementcopilot.notification.entity.Notification;
import com.placementcopilot.notification.service.NotificationService;
import com.placementcopilot.resume.entity.Resume;
import com.placementcopilot.resume.repository.ResumeRepository;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ApplicationService {

    private final JobApplicationRepository applicationRepository;
    private final ApplicationEventRepository eventRepository;
    private final DomainCatalogService domainCatalogService;
    private final ResumeRepository resumeRepository;
    private final NotificationService notificationService;

    public ApplicationService(
            JobApplicationRepository applicationRepository,
            ApplicationEventRepository eventRepository,
            DomainCatalogService domainCatalogService,
            ResumeRepository resumeRepository,
            NotificationService notificationService
    ) {
        this.applicationRepository = applicationRepository;
        this.eventRepository = eventRepository;
        this.domainCatalogService = domainCatalogService;
        this.resumeRepository = resumeRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<ApplicationSummaryDto> listApplications(UUID userId, String stageFilter, String search) {
        String normalizedStage = null;
        if (StringUtils.hasText(stageFilter)) {
            normalizedStage = stageFilter.trim().toUpperCase(Locale.ROOT);
            if (!JobApplication.ALL_STAGES.contains(normalizedStage)) {
                throw new BadRequestException("INVALID_APPLICATION_STAGE", "Unsupported stage filter: " + stageFilter);
            }
        }
        String normalizedSearch = StringUtils.hasText(search) ? search.trim().toLowerCase(Locale.ROOT) : null;

        final String stageEq = normalizedStage;
        return applicationRepository.findAllByUserIdWithRelations(userId).stream()
                .filter(a -> stageEq == null || stageEq.equals(a.getStage()))
                .filter(a -> {
                    if (normalizedSearch == null) return true;
                    return (a.getCompanyName() != null && a.getCompanyName().toLowerCase(Locale.ROOT).contains(normalizedSearch))
                            || (a.getRoleTitle() != null && a.getRoleTitle().toLowerCase(Locale.ROOT).contains(normalizedSearch))
                            || (a.getLocation() != null && a.getLocation().toLowerCase(Locale.ROOT).contains(normalizedSearch));
                })
                .map(this::toSummaryDto)
                .toList();
    }

    @Transactional
    public ApplicationSummaryDto createApplication(UUID userId, CreateApplicationRequest req) {
        String cleanUrl = validateOptionalHttpUrl(req.jobUrl());
        Domain domain = req.domainId() != null ? domainCatalogService.getActiveDomainOrThrow(req.domainId()) : null;
        Resume resume = req.resumeId() != null ? loadOwnedResume(userId, req.resumeId()) : null;

        JobApplication app = new JobApplication();
        app.setUserId(userId);
        app.setCompanyName(req.companyName().trim());
        app.setRoleTitle(req.roleTitle().trim());
        app.setStage(req.stage());
        app.setDomain(domain);
        app.setResume(resume);
        app.setJobUrl(cleanUrl);
        app.setLocation(trimToNull(req.location()));
        app.setCtcOrStipend(trimToNull(req.ctcOrStipend()));
        app.setAppliedDate(req.appliedDate());
        app.setNextActionDate(req.nextActionDate());
        app.setNotes(trimToNull(req.notes()));
        app.setDisplayOrder(0);
        app = applicationRepository.saveAndFlush(app);

        ApplicationEvent createdEvent = new ApplicationEvent();
        createdEvent.setApplication(app);
        createdEvent.setFromStage(null);
        createdEvent.setToStage(req.stage());
        createdEvent.setNote("CREATED: Added to " + req.stage());
        eventRepository.saveAndFlush(createdEvent);

        maybeNotifyStageMilestone(userId, app, null, req.stage());

        JobApplication reloaded = applicationRepository.findByIdAndUserIdWithRelations(app.getId(), userId).orElse(app);
        return toSummaryDto(reloaded);
    }

    @Transactional(readOnly = true)
    public ApplicationDetailDto getApplicationDetail(UUID userId, UUID applicationId) {
        JobApplication app = applicationRepository.findByIdAndUserIdWithRelations(applicationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found"));

        List<ApplicationEventDto> events = eventRepository.findByApplicationIdOrderByCreatedAtAsc(applicationId).stream()
                .map(this::toEventDto)
                .toList();

        return new ApplicationDetailDto(toSummaryDto(app), events);
    }

    @Transactional
    public ApplicationSummaryDto updateApplication(UUID userId, UUID applicationId, UpdateApplicationRequest req) {
        JobApplication app = applicationRepository.findByIdAndUserIdWithRelations(applicationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found"));

        if (req.companyName() != null) {
            if (!StringUtils.hasText(req.companyName())) {
                throw new BadRequestException("VALIDATION_ERROR", "companyName cannot be blank");
            }
            app.setCompanyName(req.companyName().trim());
        }
        if (req.roleTitle() != null) {
            if (!StringUtils.hasText(req.roleTitle())) {
                throw new BadRequestException("VALIDATION_ERROR", "roleTitle cannot be blank");
            }
            app.setRoleTitle(req.roleTitle().trim());
        }
        if (Boolean.TRUE.equals(req.clearDomain())) {
            app.setDomain(null);
        } else if (req.domainId() != null) {
            app.setDomain(domainCatalogService.getActiveDomainOrThrow(req.domainId()));
        }
        if (Boolean.TRUE.equals(req.clearResume())) {
            app.setResume(null);
        } else if (req.resumeId() != null) {
            app.setResume(loadOwnedResume(userId, req.resumeId()));
        }
        if (req.jobUrl() != null) {
            app.setJobUrl(validateOptionalHttpUrl(req.jobUrl()));
        }
        if (req.location() != null) {
            app.setLocation(trimToNull(req.location()));
        }
        if (req.ctcOrStipend() != null) {
            app.setCtcOrStipend(trimToNull(req.ctcOrStipend()));
        }
        if (req.appliedDate() != null) {
            app.setAppliedDate(req.appliedDate());
        }
        if (req.nextActionDate() != null) {
            app.setNextActionDate(req.nextActionDate());
        }
        if (req.notes() != null) {
            app.setNotes(trimToNull(req.notes()));
        }
        if (req.displayOrder() != null) {
            app.setDisplayOrder(Math.max(0, req.displayOrder()));
        }

        app = applicationRepository.saveAndFlush(app);
        return toSummaryDto(app);
    }

    @Transactional
    public ApplicationSummaryDto moveStage(UUID userId, UUID applicationId, MoveApplicationStageRequest req) {
        JobApplication app = applicationRepository.findByIdAndUserIdWithRelations(applicationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found"));

        String previousStage = app.getStage();
        String targetStage = req.stage();
        boolean stageChanged = !previousStage.equals(targetStage);

        app.setStage(targetStage);
        if (req.displayOrder() != null) {
            app.setDisplayOrder(Math.max(0, req.displayOrder()));
        }
        app = applicationRepository.saveAndFlush(app);

        if (stageChanged || StringUtils.hasText(req.note())) {
            ApplicationEvent event = new ApplicationEvent();
            event.setApplication(app);
            event.setFromStage(previousStage);
            event.setToStage(targetStage);
            event.setNote(StringUtils.hasText(req.note())
                    ? req.note().trim()
                    : "Moved from " + previousStage + " to " + targetStage);
            eventRepository.saveAndFlush(event);
        }

        if (stageChanged) {
            maybeNotifyStageMilestone(userId, app, previousStage, targetStage);
        }

        return toSummaryDto(app);
    }

    @Transactional
    public void deleteApplication(UUID userId, UUID applicationId) {
        JobApplication app = applicationRepository.findByIdAndUserIdWithRelations(applicationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found"));
        applicationRepository.delete(app);
    }

    private void maybeNotifyStageMilestone(UUID userId, JobApplication app, String fromStage, String toStage) {
        if (JobApplication.STAGE_INTERVIEW.equals(toStage)) {
            notificationService.createInAppNotification(
                    userId,
                    Notification.TYPE_INTERVIEW_REMINDER,
                    "Interview stage reached: " + app.getCompanyName(),
                    "Moved " + app.getRoleTitle() + " at " + app.getCompanyName()
                            + (fromStage != null ? " from " + fromStage : "") + " to INTERVIEW. Practice with AI Mock Interview!",
                    "/app/ai"
            );
        } else if (JobApplication.STAGE_OFFER.equals(toStage)) {
            notificationService.createInAppNotification(
                    userId,
                    Notification.TYPE_APPLICATION_MILESTONE,
                    "Offer received: " + app.getCompanyName(),
                    "Congratulations! Marked " + app.getRoleTitle() + " at " + app.getCompanyName() + " as OFFER.",
                    "/app/applications"
            );
        }
    }

    private Resume loadOwnedResume(UUID userId, UUID resumeId) {
        return resumeRepository.findByIdAndUserId(resumeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found"));
    }

    private String validateOptionalHttpUrl(String rawUrl) {
        if (!StringUtils.hasText(rawUrl)) {
            return null;
        }
        String trimmed = rawUrl.trim();
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
            if (!"http".equals(scheme) && !"https".equals(scheme)) {
                throw new BadRequestException("INVALID_URL", "jobUrl must start with http:// or https://");
            }
            return trimmed;
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("INVALID_URL", "Invalid jobUrl format");
        }
    }

    private String trimToNull(String val) {
        return StringUtils.hasText(val) ? val.trim() : null;
    }

    private ApplicationSummaryDto toSummaryDto(JobApplication a) {
        return new ApplicationSummaryDto(
                a.getId(),
                a.getCompanyName(),
                a.getRoleTitle(),
                a.getStage(),
                a.getDomain() != null ? a.getDomain().getId() : null,
                a.getDomain() != null ? a.getDomain().getName() : null,
                a.getResume() != null ? a.getResume().getId() : null,
                a.getResume() != null ? a.getResume().getOriginalFilename() : null,
                a.getJobUrl(),
                a.getLocation(),
                a.getCtcOrStipend(),
                a.getAppliedDate(),
                a.getNextActionDate(),
                a.getNotes(),
                a.getDisplayOrder() != null ? a.getDisplayOrder() : 0,
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }

    private ApplicationEventDto toEventDto(ApplicationEvent e) {
        return new ApplicationEventDto(
                e.getId(),
                e.getFromStage(),
                e.getToStage(),
                e.getNote(),
                e.getCreatedAt()
        );
    }
}
