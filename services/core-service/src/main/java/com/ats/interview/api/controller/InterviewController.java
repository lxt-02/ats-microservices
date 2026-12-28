package com.ats.interview.api.controller;

import com.ats.interview.api.request.CancelInterviewRequest;
import com.ats.interview.api.request.RescheduleInterviewRequest;
import com.ats.interview.api.request.ScheduleInterviewsRequest;
import com.ats.interview.api.request.SearchInterviewRequest;
import com.ats.interview.application.response.InterviewResponse;
import com.ats.interview.application.usecase.ChangeInterviewUseCase;
import com.ats.interview.application.usecase.ImportInterviewNotesUseCase;
import com.ats.interview.application.usecase.QueryInterviewsUseCase;
import com.ats.interview.application.usecase.ScheduleInterviewsUseCase;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/** Interview management (UC-02.11 – UC-02.13, UC-02.15). */
@RestController
@RequestMapping("/api/v1/interviews")
@RequiresPermission(Permissions.INTERVIEW_VIEW)
public class InterviewController {

    private static final int OK = HttpStatus.OK.value();

    private final ScheduleInterviewsUseCase scheduleInterviewsUseCase;
    private final ChangeInterviewUseCase changeInterviewUseCase;
    private final ImportInterviewNotesUseCase importInterviewNotesUseCase;
    private final QueryInterviewsUseCase queryInterviewsUseCase;

    public InterviewController(ScheduleInterviewsUseCase scheduleInterviewsUseCase,
                               ChangeInterviewUseCase changeInterviewUseCase,
                               ImportInterviewNotesUseCase importInterviewNotesUseCase,
                               QueryInterviewsUseCase queryInterviewsUseCase) {
        this.scheduleInterviewsUseCase = scheduleInterviewsUseCase;
        this.changeInterviewUseCase = changeInterviewUseCase;
        this.importInterviewNotesUseCase = importInterviewNotesUseCase;
        this.queryInterviewsUseCase = queryInterviewsUseCase;
    }

    /** UC-02.13 and interview history ({@code ?applicationId=}). */
    @GetMapping
    public ApiResponse<PageResponse<InterviewResponse>> search(@Valid SearchInterviewRequest request,
                                                               CurrentUser user) {
        return ApiResponse.success(OK, queryInterviewsUseCase.search(request.toQuery(), user));
    }

    @GetMapping("/{id}")
    public ApiResponse<InterviewResponse> get(@PathVariable Long id, CurrentUser user) {
        return ApiResponse.success(OK, queryInterviewsUseCase.get(id, user));
    }

    /** UC-02.11 / UC-02.15, one or many candidates; invitations are emailed. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission(Permissions.INTERVIEW_MANAGE)
    public ApiResponse<List<InterviewResponse>> schedule(@Valid @RequestBody ScheduleInterviewsRequest request,
                                                         CurrentUser user) {
        return ApiResponse.success(HttpStatus.CREATED.value(), "Interview scheduled. Invitations are being sent.",
                scheduleInterviewsUseCase.execute(request.toCommand(), user));
    }

    @PutMapping("/{id}")
    @RequiresPermission(Permissions.INTERVIEW_MANAGE)
    public ApiResponse<InterviewResponse> reschedule(@PathVariable Long id,
                                                     @Valid @RequestBody RescheduleInterviewRequest request,
                                                     CurrentUser user) {
        return ApiResponse.success(OK, changeInterviewUseCase.reschedule(request.toCommand(id), user));
    }

    @PostMapping("/{id}/cancel")
    @RequiresPermission(Permissions.INTERVIEW_MANAGE)
    public ApiResponse<InterviewResponse> cancel(@PathVariable Long id,
                                                 @Valid @RequestBody(required = false) CancelInterviewRequest request,
                                                 CurrentUser user) {
        return ApiResponse.success(OK, changeInterviewUseCase.cancel(id, request == null ? null : request.reason(),
                user));
    }

    /** UC-02.12: form field {@code file}, the completed Interview Notes (.xlsx). */
    @PostMapping(path = "/{id}/notes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequiresPermission(Permissions.INTERVIEW_MANAGE)
    public ApiResponse<InterviewResponse> importNotes(@PathVariable Long id, @RequestPart("file") MultipartFile file,
                                                      CurrentUser user) {
        return ApiResponse.success(OK, "Interview results imported.",
                importInterviewNotesUseCase.execute(id, file.getOriginalFilename(), bytes(file), user));
    }

    @GetMapping("/{id}/notes/file")
    public ResponseEntity<byte[]> downloadNotes(@PathVariable Long id, CurrentUser user) {
        return Downloads.of(importInterviewNotesUseCase.downloadNotes(id, user));
    }

    static byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not read the uploaded file", ex);
        }
    }
}
