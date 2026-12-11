package com.learne.backend.teacher.student.controller;

import com.learne.backend.domain.auth.User;
import com.learne.backend.shared.api.ApiMessageResponse;
import com.learne.backend.shared.pagination.NumberedPageResponse;
import com.learne.backend.teacher.student.dto.CreateTeacherStudentRequest;
import com.learne.backend.teacher.student.dto.TeacherStudentInvitationResponse;
import com.learne.backend.teacher.student.dto.TeacherStudentResponse;
import com.learne.backend.teacher.student.dto.UpdateTeacherStudentEmailRequest;
import com.learne.backend.teacher.student.service.TeacherStudentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/teacher/students")
class TeacherStudentController {
    private final TeacherStudentService teacherStudentService;

    TeacherStudentController(TeacherStudentService teacherStudentService) {
        this.teacherStudentService = teacherStudentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TeacherStudentResponse create(@Valid @RequestBody CreateTeacherStudentRequest request,
            Authentication authentication) {
        return teacherStudentService.create((User) authentication.getPrincipal(), request);
    }

    @GetMapping
    NumberedPageResponse<TeacherStudentResponse> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String q,
            Authentication authentication) {
        int normalizedPage = page == null ? 0 : Math.max(0, page);
        int normalizedSize = size == null ? 20 : Math.max(1, Math.min(size, 100));
        return teacherStudentService.list((User) authentication.getPrincipal(), normalizedPage, normalizedSize, q);
    }

    @PostMapping("/{studentId}/lock")
    ApiMessageResponse lock(@PathVariable long studentId, Authentication authentication) {
        teacherStudentService.lock((User) authentication.getPrincipal(), studentId);
        return new ApiMessageResponse("Student locked successfully.");
    }

    @PostMapping("/{studentId}/unlock")
    ApiMessageResponse unlock(@PathVariable long studentId, Authentication authentication) {
        teacherStudentService.unlock((User) authentication.getPrincipal(), studentId);
        return new ApiMessageResponse("Student unlocked successfully.");
    }

    @PostMapping("/{studentId}/invitation/resend")
    @ResponseStatus(HttpStatus.ACCEPTED)
    TeacherStudentInvitationResponse resend(@PathVariable long studentId, Authentication authentication) {
        return teacherStudentService.resend((User) authentication.getPrincipal(), studentId);
    }

    @PatchMapping("/{studentId}/email")
    TeacherStudentResponse correctEmail(@PathVariable long studentId,
            @Valid @RequestBody UpdateTeacherStudentEmailRequest request,
            Authentication authentication) {
        return teacherStudentService.correctEmail((User) authentication.getPrincipal(), studentId, request);
    }
}
