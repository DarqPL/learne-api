package com.learne.backend.teacher.student.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTeacherStudentRequest(
        @NotBlank @Size(max = 255) String fullName,
        @NotBlank @Email @Size(max = 255) String email) {

    public CreateTeacherStudentRequest {
        fullName = trimUnlessControl(fullName);
        email = trimUnlessControl(email);
    }

    /** Trims ordinary padding before bean validation but leaves control characters for the service to reject. */
    private static String trimUnlessControl(String value) {
        if (value == null || value.chars().anyMatch(Character::isISOControl)) return value;
        return value.trim();
    }
}
