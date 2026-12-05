package com.placementcopilot.application.entity;

import com.placementcopilot.common.entity.BaseEntity;
import com.placementcopilot.domain.entity.Domain;
import com.placementcopilot.resume.entity.Resume;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "job_applications")
public class JobApplication extends BaseEntity {

    public static final String STAGE_WISHLIST = "WISHLIST";
    public static final String STAGE_APPLIED = "APPLIED";
    public static final String STAGE_ONLINE_ASSESSMENT = "ONLINE_ASSESSMENT";
    public static final String STAGE_INTERVIEW = "INTERVIEW";
    public static final String STAGE_OFFER = "OFFER";
    public static final String STAGE_REJECTED = "REJECTED";

    public static final List<String> ALL_STAGES = List.of(
            STAGE_WISHLIST,
            STAGE_APPLIED,
            STAGE_ONLINE_ASSESSMENT,
            STAGE_INTERVIEW,
            STAGE_OFFER,
            STAGE_REJECTED
    );

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "company_name", nullable = false, length = 180)
    private String companyName;

    @Column(name = "role_title", nullable = false, length = 180)
    private String roleTitle;

    @Column(name = "stage", nullable = false, length = 30)
    private String stage;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "domain_id")
    private Domain domain;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resume_id")
    private Resume resume;

    @Column(name = "job_url", length = 1000)
    private String jobUrl;

    @Column(name = "location", length = 150)
    private String location;

    @Column(name = "ctc_or_stipend", length = 120)
    private String ctcOrStipend;

    @Column(name = "applied_date")
    private LocalDate appliedDate;

    @Column(name = "next_action_date")
    private LocalDate nextActionDate;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder = 0;

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getRoleTitle() {
        return roleTitle;
    }

    public void setRoleTitle(String roleTitle) {
        this.roleTitle = roleTitle;
    }

    public String getStage() {
        return stage;
    }

    public void setStage(String stage) {
        this.stage = stage;
    }

    public Domain getDomain() {
        return domain;
    }

    public void setDomain(Domain domain) {
        this.domain = domain;
    }

    public Resume getResume() {
        return resume;
    }

    public void setResume(Resume resume) {
        this.resume = resume;
    }

    public String getJobUrl() {
        return jobUrl;
    }

    public void setJobUrl(String jobUrl) {
        this.jobUrl = jobUrl;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getCtcOrStipend() {
        return ctcOrStipend;
    }

    public void setCtcOrStipend(String ctcOrStipend) {
        this.ctcOrStipend = ctcOrStipend;
    }

    public LocalDate getAppliedDate() {
        return appliedDate;
    }

    public void setAppliedDate(LocalDate appliedDate) {
        this.appliedDate = appliedDate;
    }

    public LocalDate getNextActionDate() {
        return nextActionDate;
    }

    public void setNextActionDate(LocalDate nextActionDate) {
        this.nextActionDate = nextActionDate;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Integer getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(Integer displayOrder) {
        this.displayOrder = displayOrder;
    }
}
