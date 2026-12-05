package com.placementcopilot.ai.entity;

import com.placementcopilot.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "ai_configs")
public class AiConfig extends BaseEntity {

    @Column(name = "feature_key", nullable = false, unique = true, length = 50)
    private String featureKey;

    @Column(name = "model_name", nullable = false, length = 100)
    private String modelName;

    @Column(name = "fallback_model_name", length = 100)
    private String fallbackModelName;

    @Column(name = "temperature", nullable = false, precision = 3, scale = 2)
    private BigDecimal temperature = new BigDecimal("0.30");

    @Column(name = "max_output_tokens", nullable = false)
    private Integer maxOutputTokens = 2048;

    @Column(name = "daily_user_limit", nullable = false)
    private Integer dailyUserLimit = 50;

    @Column(name = "system_prompt_override", columnDefinition = "TEXT")
    private String systemPromptOverride;

    @Column(name = "is_enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "updated_by")
    private UUID updatedBy;

    public String getFeatureKey() {
        return featureKey;
    }

    public void setFeatureKey(String featureKey) {
        this.featureKey = featureKey;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getFallbackModelName() {
        return fallbackModelName;
    }

    public void setFallbackModelName(String fallbackModelName) {
        this.fallbackModelName = fallbackModelName;
    }

    public BigDecimal getTemperature() {
        return temperature;
    }

    public void setTemperature(BigDecimal temperature) {
        this.temperature = temperature;
    }

    public Integer getMaxOutputTokens() {
        return maxOutputTokens;
    }

    public void setMaxOutputTokens(Integer maxOutputTokens) {
        this.maxOutputTokens = maxOutputTokens;
    }

    public Integer getDailyUserLimit() {
        return dailyUserLimit;
    }

    public void setDailyUserLimit(Integer dailyUserLimit) {
        this.dailyUserLimit = dailyUserLimit;
    }

    public String getSystemPromptOverride() {
        return systemPromptOverride;
    }

    public void setSystemPromptOverride(String systemPromptOverride) {
        this.systemPromptOverride = systemPromptOverride;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public UUID getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(UUID updatedBy) {
        this.updatedBy = updatedBy;
    }
}
