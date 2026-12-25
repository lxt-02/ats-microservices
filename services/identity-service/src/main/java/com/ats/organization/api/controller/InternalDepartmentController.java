package com.ats.organization.api.controller;

import com.ats.organization.application.contract.DepartmentDirectory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Service-to-service API behind {@link DepartmentDirectory}; guarded by the internal token. */
@RestController
@RequestMapping("/internal/departments")
public class InternalDepartmentController {

    private final DepartmentDirectory departments;

    public InternalDepartmentController(DepartmentDirectory departments) {
        this.departments = departments;
    }

    /** Names of the existing departments among {@code ids}; unknown or deleted ids are left out. */
    @GetMapping("/names")
    public Map<Long, String> findNames(@RequestParam List<Long> ids) {
        return departments.findNames(ids);
    }
}
