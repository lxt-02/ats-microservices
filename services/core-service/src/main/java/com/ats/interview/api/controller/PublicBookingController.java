package com.ats.interview.api.controller;

import com.ats.interview.api.request.BookSlotRequest;
import com.ats.interview.application.response.PublicBookingResponse;
import com.ats.interview.application.usecase.BookInterviewUseCase;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** UC-01.13: the candidate chooses a time with the link of the invitation, without an account. */
@RestController
@RequestMapping("/api/v1/public/interview-bookings/{token}")
public class PublicBookingController extends BaseController {

    private final BookInterviewUseCase useCase;

    public PublicBookingController(BookInterviewUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public ApiResponse<PublicBookingResponse> view(@PathVariable String token) {
        return ok(useCase.view(token));
    }

    /** Books the interview, or moves it when it is booked already. */
    @PostMapping
    public ApiResponse<PublicBookingResponse> choose(@PathVariable String token,
                                                     @Valid @RequestBody BookSlotRequest request) {
        return ok(useCase.choose(token, request.slotId()));
    }

    @PostMapping("/none-suitable")
    public ApiResponse<Void> noneSuitable(@PathVariable String token) {
        useCase.reportUnsuitable(token);
        return ok("Thank you. The recruiter will contact you.", null);
    }
}
