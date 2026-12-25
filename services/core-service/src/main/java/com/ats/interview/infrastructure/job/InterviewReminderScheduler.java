package com.ats.interview.infrastructure.job;

import com.ats.interview.application.usecase.RemindInterviewsUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class InterviewReminderScheduler {

    private final RemindInterviewsUseCase remindInterviews;

    public InterviewReminderScheduler(RemindInterviewsUseCase remindInterviews) {
        this.remindInterviews = remindInterviews;
    }

    @Scheduled(cron = "${ats.interviews.reminder-cron:0 * * * * *}")
    public void remind() {
        remindInterviews.execute();
    }
}
