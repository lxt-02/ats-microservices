package com.ats.interview.api.controller;

import com.ats.interview.application.contract.BookingEmail;
import com.ats.interview.application.usecase.InviteToBookUseCase;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Service-to-service API for notification-service; guarded by the internal token, not by user JWTs. */
@RestController
@RequestMapping("/internal/interview-invitations")
public class InternalBookingController {

    private final InviteToBookUseCase useCase;

    public InternalBookingController(InviteToBookUseCase useCase) {
        this.useCase = useCase;
    }

    /** Every call creates a new link. */
    @PostMapping("/{id}/email")
    public BookingEmail email(@PathVariable Long id) {
        return useCase.prepareEmail(id);
    }
}
