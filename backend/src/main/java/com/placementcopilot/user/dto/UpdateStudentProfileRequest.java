package com.placementcopilot.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateStudentProfileRequest(
        @Size(min = 2, max = 150, message = "Full name must be between 2 and 150 characters")
        String fullName,

        @Size(max = 200, message = "College name must be at most 200 characters")
        String collegeName,

        @Size(max = 100, message = "Degree must be at most 100 characters")
        String degree,

        @Min(value = 2000, message = "Graduation year must be at least 2000")
        @Max(value = 2100, message = "Graduation year must be at most 2100")
        Integer graduationYear,

        @Size(max = 150, message = "Target role must be at most 150 characters")
        String targetRole,

        @Pattern(
                regexp = "^(FRESHER|INTERN|EXPERIENCED)$",
                message = "Experience level must be FRESHER, INTERN, or EXPERIENCED"
        )
        String experienceLevel,

        @Min(value = 15, message = "Daily study target must be at least 15 minutes")
        @Max(value = 720, message = "Daily study target must be at most 720 minutes")
        Integer dailyStudyMinutesTarget,

        @Size(max = 64, message = "Timezone must be a valid IANA zone ID")
        String timezone,

        @Size(max = 255, message = "GitHub URL must be at most 255 characters")
        @Pattern(regexp = "^$|^https?://.*", message = "GitHub URL must start with http:// or https://")
        String githubUrl,

        @Size(max = 255, message = "LinkedIn URL must be at most 255 characters")
        @Pattern(regexp = "^$|^https?://.*", message = "LinkedIn URL must start with http:// or https://")
        String linkedinUrl,

        @Size(max = 2000, message = "Bio must be at most 2000 characters")
        String bio
) {
}
