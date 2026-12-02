package com.placementcopilot.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record UpdateEnrolledDomainsRequest(
        @NotNull(message = "Domains list is required")
        @Valid
        List<@NotNull(message = "Domain selection item must not be null") DomainSelectionItem> domains
) {
    public record DomainSelectionItem(
            @NotNull(message = "domainId is required")
            UUID domainId,

            @DecimalMin(value = "0.01", message = "priorityWeight must be greater than zero")
            BigDecimal priorityWeight
    ) {
    }
}
