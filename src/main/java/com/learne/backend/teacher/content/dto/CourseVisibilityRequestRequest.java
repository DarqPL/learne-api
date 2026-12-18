package com.learne.backend.teacher.content.dto;

import com.learne.backend.teacher.content.enums.CourseVisibilityRequestType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CourseVisibilityRequestRequest(
        @NotNull CourseVisibilityRequestType type,
        @NotBlank @Size(max = 2000) String reason
) {
    public CourseVisibilityRequestRequest {
        if (reason != null) reason = reason.trim();
    }
}
