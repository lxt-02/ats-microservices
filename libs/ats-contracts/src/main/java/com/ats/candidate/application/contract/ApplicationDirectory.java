package com.ats.candidate.application.contract;

import com.ats.shared.security.CurrentUser;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;

/** What other modules may read and do with job applications. Access checks follow BRULE-01 / BRULE-05. */
public interface ApplicationDirectory {

    Optional<ApplicationInfo> findById(Long applicationId);

    Map<Long, ApplicationInfo> findByIds(Collection<Long> applicationIds);

    /** The team the hiring manager chose for the candidate (UC-03.3); empty before that decision. */
    Optional<Long> findAssignedTeam(Long applicationId);

    /** The application, if the user may change its pipeline (the job's recruiter or an admin); 404/403 otherwise. */
    ApplicationInfo ensureCanManage(Long applicationId, CurrentUser user);

    /** The application, if the user may see it (recruiter or hiring manager of the job, admin); 404/403 otherwise. */
    ApplicationInfo ensureCanView(Long applicationId, CurrentUser user);

    /**
     * Moves the application along the pipeline (BRULE-12, audited, events published). The caller has checked
     * access. {@code targetStatus} is an ApplicationStatus name.
     */
    ApplicationInfo moveTo(Long applicationId, String targetStatus, String note, String actor);

    /** Adds an evaluation note (UC-02.8) written by {@code authorId}. */
    void addNote(Long applicationId, Long authorId, String content);

    Optional<CvFile> loadCv(Long applicationId);
}
