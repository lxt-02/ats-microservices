package com.ats.interview.application.service;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.interview.application.contract.InterviewInfo;
import com.ats.interview.application.port.out.InterviewReadQuery.InterviewRow;
import com.ats.interview.application.response.InterviewResponse;
import com.ats.interview.application.response.InterviewTemplateResponse;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.aggregate.InterviewTemplate;
import com.ats.interview.domain.valueobject.InterviewNotes;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Builds responses, adding candidate and job names from the Candidate and Job modules. */
@Component
public class InterviewAssembler {

    private final ApplicationDirectory applications;
    private final JobDirectory jobs;

    public InterviewAssembler(ApplicationDirectory applications, JobDirectory jobs) {
        this.applications = applications;
        this.jobs = jobs;
    }

    public InterviewResponse toResponse(Interview interview) {
        return toResponses(List.of(interview)).get(0);
    }

    public List<InterviewResponse> toResponses(Collection<Interview> interviews) {
        Map<Long, ApplicationInfo> apps = applications.findByIds(interviews.stream()
                .map(Interview::getApplicationId).toList());
        Map<Long, JobInfo> jobInfos = jobs.findByIds(interviews.stream().map(Interview::getJobId).toList());
        return interviews.stream().map(interview -> {
            InterviewNotes notes = interview.getNotes();
            return response(interview.getId(), interview.getApplicationId(), interview.getJobId(),
                    interview.getCandidateId(), interview.getRound().name(), interview.getStatus().name(),
                    interview.getScheduledAt(), interview.getDurationMinutes(), interview.getLocation(),
                    new InterviewResponse.Interviewer(interview.getInterviewerName(),
                            interview.getInterviewerEmail(), interview.getInterviewerUserId()),
                    interview.getTemplateId(),
                    notes == null ? null : new InterviewResponse.Notes(notes.interviewerName(),
                            notes.interviewDate(), notes.result() == null ? null : notes.result().name(),
                            notes.score(), notes.comments(), interview.getNotesFileName(),
                            interview.getNotesImportedAt()),
                    interview.getCancelReason(), apps, jobInfos);
        }).toList();
    }

    public List<InterviewResponse> rowsToResponses(List<InterviewRow> rows) {
        Map<Long, ApplicationInfo> apps = applications.findByIds(rows.stream().map(InterviewRow::applicationId)
                .toList());
        Map<Long, JobInfo> jobInfos = jobs.findByIds(rows.stream().map(InterviewRow::jobId).toList());
        return rows.stream().map(row -> response(row.id(), row.applicationId(), row.jobId(), row.candidateId(),
                row.round(), row.status(), row.scheduledAt(),
                row.durationMinutes() == null ? 0 : row.durationMinutes(), row.location(),
                new InterviewResponse.Interviewer(row.interviewerName(), row.interviewerEmail(),
                        row.interviewerUserId()), null,
                row.result() == null ? null : new InterviewResponse.Notes(null, row.interviewDate(), row.result(),
                        row.score(), row.comments(), row.notesFileName(), row.notesImportedAt()),
                null, apps, jobInfos)).toList();
    }

    public static InterviewInfo toInfo(Interview interview) {
        InterviewNotes notes = interview.getNotes();
        return new InterviewInfo(interview.getId(), interview.getApplicationId(), interview.getJobId(),
                interview.getCandidateId(), interview.getRound().name(), interview.getStatus().name(),
                interview.getScheduledAt(), interview.getDurationMinutes(), interview.getLocation(),
                interview.getInterviewerName(), interview.getInterviewerEmail(), interview.getInterviewerUserId(),
                interview.getTemplateId(),
                notes == null || notes.result() == null ? null : notes.result().name(),
                notes == null ? null : notes.score(), notes == null ? null : notes.comments(),
                notes == null ? null : notes.interviewDate(), interview.getCancelReason());
    }

    public static InterviewTemplateResponse toResponse(InterviewTemplate template) {
        return new InterviewTemplateResponse(template.getId(), template.getName(), template.getFileName(),
                template.getSizeBytes(), template.isActive(), template.getCreatedAt(), template.getUpdatedAt());
    }

    private static InterviewResponse response(Long id, Long applicationId, Long jobId, Long candidateId, String round,
                                              String status, java.time.Instant scheduledAt, int duration,
                                              String location, InterviewResponse.Interviewer interviewer,
                                              Long templateId, InterviewResponse.Notes notes, String cancelReason,
                                              Map<Long, ApplicationInfo> apps, Map<Long, JobInfo> jobInfos) {
        ApplicationInfo app = apps.get(applicationId);
        JobInfo job = jobInfos.get(jobId);
        return new InterviewResponse(id, applicationId, app == null ? null : app.code(), jobId,
                job == null ? null : job.title(), candidateId, app == null ? null : app.candidateName(),
                app == null ? null : app.candidateEmail(), round, status, scheduledAt, duration, location,
                interviewer, templateId, notes, cancelReason);
    }
}
