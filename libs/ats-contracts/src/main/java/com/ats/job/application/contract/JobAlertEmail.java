package com.ats.job.application.contract;

import java.util.List;

/**
 * An email to a subscriber of job alerts. Only given over the internal API.
 *
 * @param criteria what the subscriber wants to hear about, e.g. {@code java, Engineering, Hanoi}
 * @param jobs     new jobs; empty in the email that asks to confirm the subscription
 */
public record JobAlertEmail(String recipientEmail, String linkToken, String criteria, List<Job> jobs) {

    public record Job(Long id, String title, String location) {
    }
}
