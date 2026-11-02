package com.learningplatform.backend.admin;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.security.Role;

import lombok.RequiredArgsConstructor;

/** Read-only, role-filtered view over {@code /admin/users}; see CLAUDE.md §6. */
@RestController
@RequestMapping("/api/v1/admin/teachers")
@RequiredArgsConstructor
public class AdminTeacherController {

    private final AdminUserService adminUserService;

    @GetMapping
    public List<AdminUserDto> listTeachers() {
        return adminUserService.listUsers(Role.TEACHER);
    }
}
