package com.placementcopilot.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;

public record EnrollDomainRequest(
        @DecimalMin(value = "0.01", message = "Priority weight must be greater than zero")
        BigDecimal priorityWeight
) {
}
