package com.ats.reporting.api.controller;

import com.ats.reporting.application.response.PipelineReportResponse;
import com.ats.reporting.application.response.ReportFile;
import com.ats.reporting.application.response.SourceReportResponse;
import com.ats.reporting.application.usecase.RecruitmentReportUseCase;
import com.ats.reporting.application.usecase.RecruitmentReportUseCase.Format;
import com.ats.reporting.application.usecase.RecruitmentReportUseCase.GroupBy;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * Dashboard analytics (UC-03.5, UC-03.6): {@code ?jobId=&departmentId=&from=2026-01-01&to=2026-12-31}
 * (application dates, GMT+7).
 */
@RestController
@RequestMapping("/api/v1/reports")
@RequiresPermission(Permissions.REPORT_VIEW)
public class ReportController {

    private static final int OK = HttpStatus.OK.value();

    private final RecruitmentReportUseCase useCase;

    public ReportController(RecruitmentReportUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping("/pipeline")
    public ApiResponse<PipelineReportResponse> pipeline(
            @RequestParam(required = false) Long jobId, @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            CurrentUser user) {
        return ApiResponse.success(OK, useCase.pipeline(jobId, departmentId, from, to, user));
    }

    @GetMapping("/sources")
    public ApiResponse<SourceReportResponse> sources(
            @RequestParam(required = false) Long jobId, @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "SOURCE") GroupBy groupBy, CurrentUser user) {
        return ApiResponse.success(OK, useCase.sources(jobId, departmentId, from, to, groupBy, user));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) Long jobId, @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "XLSX") Format format, CurrentUser user) {
        ReportFile file = useCase.export(jobId, departmentId, from, to, format, user);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(file.content());
    }
}
