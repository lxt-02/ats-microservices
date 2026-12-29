package com.ats.integration.core;

import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.candidate.application.contract.CvFile;
import com.ats.interview.application.contract.BookingEmail;
import com.ats.interview.application.contract.InterviewInfo;
import com.ats.interview.application.contract.TemplateFile;
import com.ats.job.application.contract.JobAlertEmail;
import com.ats.job.application.contract.JobInfo;
import com.ats.matching.application.contract.JobInvitationEmail;
import com.ats.offer.application.contract.OfferEmail;
import com.ats.privacy.application.contract.ErasureOrder;
import com.ats.privacy.application.contract.PrivacyAnswerEmail;
import com.ats.privacy.application.contract.PrivacyLinkEmail;
import com.ats.sla.application.contract.SlaAlertEmail;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Set;

/** The internal API of core-service. */
@FeignClient(name = "core-service", url = "${ats.core.url}", path = "/internal")
public interface CoreApi {

    @GetMapping("/jobs/{id}")
    JobInfo findJob(@PathVariable("id") Long id);

    @GetMapping("/applications/{id}")
    ApplicationInfo findApplication(@PathVariable("id") Long id);

    @PostMapping("/applications/{id}/access")
    ApplicationInfo checkAccess(@PathVariable("id") Long id, @RequestBody Access access);

    @PostMapping("/applications/{id}/moves")
    ApplicationInfo moveApplication(@PathVariable("id") Long id, @RequestBody Move move);

    @PostMapping("/applications/{id}/notes")
    void addNote(@PathVariable("id") Long id, @RequestBody Note note);

    /** Null without a CV. */
    @GetMapping("/applications/{id}/cv")
    CvFile findCv(@PathVariable("id") Long applicationId);

    @GetMapping("/interviews/{id}")
    InterviewInfo findInterview(@PathVariable("id") Long id);

    @GetMapping("/interview-templates/{id}/file")
    TemplateFile findInterviewTemplate(@PathVariable("id") Long id);

    @PostMapping("/interview-invitations/{id}/email")
    BookingEmail bookingEmail(@PathVariable("id") Long invitationId);

    @PostMapping("/offers/{id}/candidate-email")
    OfferEmail offerEmail(@PathVariable("id") Long offerId);

    @PostMapping("/offers/{id}/approvals/{approvalId}/email")
    OfferEmail offerApprovalEmail(@PathVariable("id") Long offerId, @PathVariable("approvalId") Long approvalId);

    @GetMapping("/sla-alerts/{id}/email")
    SlaAlertEmail slaAlertEmail(@PathVariable("id") Long alertId);

    @GetMapping("/job-invitations/{id}/email")
    JobInvitationEmail jobInvitationEmail(@PathVariable("id") Long invitationId);

    @GetMapping("/job-alerts/{id}/email")
    JobAlertEmail jobAlertEmail(@PathVariable("id") Long alertId, @RequestParam("jobIds") List<Long> jobIds);

    @PostMapping("/privacy-links/{id}/email")
    PrivacyLinkEmail privacyLinkEmail(@PathVariable("id") Long linkId);

    @GetMapping("/privacy-requests/{id}")
    ErasureOrder findErasureOrder(@PathVariable("id") Long requestId);

    /** Null when there is nothing to send. */
    @GetMapping("/privacy-requests/{id}/last-email")
    PrivacyAnswerEmail privacyAnswerEmail(@PathVariable("id") Long requestId);

    @PostMapping("/privacy-requests/{id}/last-email/sent")
    void privacyAnswerSent(@PathVariable("id") Long requestId);

    record Access(Long userId, Set<String> roles, boolean manage) {
    }

    record Move(String toStatus, String note, String actor) {
    }

    record Note(Long authorId, String content) {
    }
}
