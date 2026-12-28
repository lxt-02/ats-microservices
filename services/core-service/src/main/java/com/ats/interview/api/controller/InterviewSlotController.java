package com.ats.interview.api.controller;

import com.ats.interview.api.request.InviteToBookRequest;
import com.ats.interview.api.request.PreviewSlotsRequest;
import com.ats.interview.api.request.PublishSlotsRequest;
import com.ats.interview.application.response.BookingInvitationResponse;
import com.ats.interview.application.response.InvitationsSentResponse;
import com.ats.interview.application.response.SlotPreviewResponse;
import com.ats.interview.application.response.SlotResponse;
import com.ats.interview.application.usecase.InviteToBookUseCase;
import com.ats.interview.application.usecase.ManageInterviewSlotsUseCase;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.SlotStatus;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** UC-02.21 Publish Interview Slots and invite candidates to choose one. */
@RestController
@RequestMapping("/api/v1")
@RequiresPermission(Permissions.INTERVIEW_MANAGE)
public class InterviewSlotController extends BaseController {

    private final ManageInterviewSlotsUseCase slots;
    private final InviteToBookUseCase invitations;

    public InterviewSlotController(ManageInterviewSlotsUseCase slots, InviteToBookUseCase invitations) {
        this.slots = slots;
        this.invitations = invitations;
    }

    @PostMapping("/interview-slots/preview")
    public ApiResponse<List<SlotPreviewResponse>> preview(@Valid @RequestBody PreviewSlotsRequest request,
                                                          CurrentUser user) {
        return ok(slots.preview(request.toCommand(), user));
    }

    @PostMapping("/interview-slots")
    public ResponseEntity<ApiResponse<List<SlotResponse>>> publish(@Valid @RequestBody PublishSlotsRequest request,
                                                                   CurrentUser user) {
        return created(slots.publish(request.toCommand(), user));
    }

    @GetMapping("/interview-slots")
    public ApiResponse<List<SlotResponse>> list(@RequestParam Long jobId,
                                                @RequestParam(required = false) InterviewRound round,
                                                @RequestParam(required = false) SlotStatus status, CurrentUser user) {
        return ok(slots.list(jobId, round, status, user));
    }

    @PostMapping("/interview-slots/{id}/cancel")
    public ApiResponse<Void> cancel(@PathVariable Long id, CurrentUser user) {
        slots.cancel(id, user);
        return ok(null);
    }

    @PostMapping("/interview-invitations")
    public ResponseEntity<ApiResponse<InvitationsSentResponse>> invite(
            @Valid @RequestBody InviteToBookRequest request, CurrentUser user) {
        return created(invitations.invite(request.jobId(), request.round(), request.applicationIds(), user));
    }

    @GetMapping("/interview-invitations")
    public ApiResponse<List<BookingInvitationResponse>> invitations(
            @RequestParam Long jobId, @RequestParam(required = false) InterviewRound round, CurrentUser user) {
        return ok(invitations.list(jobId, round, user));
    }
}
