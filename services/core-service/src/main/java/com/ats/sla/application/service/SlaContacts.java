package com.ats.sla.application.service;

import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.offer.application.contract.HrDirector;
import com.ats.sla.domain.enums.SlaRole;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** The person behind a role, at the moment it is asked: a job can get another recruiter while the clock runs. */
@Component
public class SlaContacts {

    private final JobDirectory jobs;
    private final UserAccountContract users;
    private final HrDirector hrDirector;

    public SlaContacts(JobDirectory jobs, UserAccountContract users, HrDirector hrDirector) {
        this.jobs = jobs;
        this.users = users;
        this.hrDirector = hrDirector;
    }

    /** Null for the HR director, and for a job without a hiring manager. */
    public Long userId(SlaRole role, Long jobId) {
        return switch (role) {
            case RECRUITER -> jobs.findById(jobId).map(JobInfo::recruiterId).orElse(null);
            case HIRING_MANAGER -> jobs.findById(jobId).map(JobInfo::hiringManagerId).orElse(null);
            case HR_DIRECTOR -> null;
        };
    }

    public Optional<Contact> contact(SlaRole role, Long userId) {
        if (role == SlaRole.HR_DIRECTOR) {
            return hrDirector.findEmail().map(email -> new Contact("HR Director", email));
        }
        return userId == null ? Optional.empty()
                : users.findById(userId).map(SlaContacts::toContact);
    }

    private static Contact toContact(UserResponse user) {
        return new Contact(user.fullName(), user.email());
    }

    public record Contact(String name, String email) {
    }
}
