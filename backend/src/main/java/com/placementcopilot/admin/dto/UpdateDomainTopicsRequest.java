package com.placementcopilot.admin.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record UpdateDomainTopicsRequest(
        @NotNull(message = "syllabusVersionId is required")
        UUID syllabusVersionId,

        @NotNull(message = "items list is required")
        @Valid
        List<DomainTopicItem> items
) {
    public record DomainTopicItem(
            @NotNull(message = "topicId is required")
            UUID topicId,

            @NotNull(message = "displayOrder is required")
            @Min(value = 0, message = "displayOrder must be >= 0")
            Integer displayOrder,

            boolean core
    ) {
    }
}
