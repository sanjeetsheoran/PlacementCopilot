package com.placementcopilot.resume.entity;

import com.placementcopilot.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "resume_analyses")
public class ResumeAnalysis extends BaseEntity {

    public static final String TYPE_GENERAL_REVIEW = "GENERAL_REVIEW";
    public static final String TYPE_JD_MATCH = "JD_MATCH";

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resume_id", nullable = false)
    private Resume resume;

    @Column(name = "analysis_type", nullable = false, length = 30)
    private String analysisType;

    @Column(name = "target_role", length = 150)
    private String targetRole;

    @Column(name = "company_name", length = 150)
    private String companyName;

    @Column(name = "job_description_text", columnDefinition = "TEXT")
    private String jobDescriptionText;

    @Column(name = "overall_score", nullable = false)
    private Integer overallScore;

    @Column(name = "match_percentage")
    private Integer matchPercentage;

    @Column(name = "structured_result_json", nullable = false, columnDefinition = "TEXT")
    private String structuredResultJson;

    @Column(name = "model_used", nullable = false, length = 100)
    private String modelUsed;

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public Resume getResume() {
        return resume;
    }

    public void setResume(Resume resume) {
        this.resume = resume;
    }

    public String getAnalysisType() {
        return analysisType;
    }

    public void setAnalysisType(String analysisType) {
        this.analysisType = analysisType;
    }

    public String getTargetRole() {
        return targetRole;
    }

    public void setTargetRole(String targetRole) {
        this.targetRole = targetRole;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getJobDescriptionText() {
        return jobDescriptionText;
    }

    public void setJobDescriptionText(String jobDescriptionText) {
        this.jobDescriptionText = jobDescriptionText;
    }

    public Integer getOverallScore() {
        return overallScore;
    }

    public void setOverallScore(Integer overallScore) {
        this.overallScore = overallScore;
    }

    public Integer getMatchPercentage() {
        return matchPercentage;
    }

    public void setMatchPercentage(Integer matchPercentage) {
        this.matchPercentage = matchPercentage;
    }

    public String getStructuredResultJson() {
        return structuredResultJson;
    }

    public void setStructuredResultJson(String structuredResultJson) {
        this.structuredResultJson = structuredResultJson;
    }

    public String getModelUsed() {
        return modelUsed;
    }

    public void setModelUsed(String modelUsed) {
        this.modelUsed = modelUsed;
    }
}
