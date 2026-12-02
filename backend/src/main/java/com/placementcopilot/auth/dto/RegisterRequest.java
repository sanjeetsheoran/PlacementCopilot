package com.placementcopilot.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 150, message = "Full name must be between 2 and 150 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Must be a valid email address")
        @Size(max = 255, message = "Email must be at most 255 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "Password must include at least one uppercase letter, one lowercase letter, and one digit"
        )
        String password,

        @Size(max = 200, message = "College name must be at most 200 characters")
        String collegeName,

        @Size(max = 100, message = "Degree must be at most 100 characters")
        String degree,

        @Min(value = 2000, message = "Graduation year must be at least 2000")
        @Max(value = 2100, message = "Graduation year must be at most 2100")
        Integer graduationYear,

        @Size(max = 150, message = "Target role must be at most 150 characters")
        String targetRole
) {
}
