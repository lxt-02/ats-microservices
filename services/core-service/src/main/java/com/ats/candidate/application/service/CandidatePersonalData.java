package com.ats.candidate.application.service;

import com.ats.candidate.application.contract.ExperienceYears;
import com.ats.candidate.application.port.out.CandidateDataStore;
import com.ats.candidate.application.port.out.CvFileStorage;
import com.ats.candidate.domain.aggregate.Candidate;
import com.ats.candidate.domain.aggregate.Cv;
import com.ats.candidate.domain.aggregate.JobApplication;
import com.ats.candidate.domain.repository.CandidateRepository;
import com.ats.candidate.domain.repository.CvRepository;
import com.ats.candidate.domain.repository.JobApplicationRepository;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.job.application.contract.SkillCatalog;
import com.ats.job.application.contract.SkillInfo;
import com.ats.privacy.application.contract.PersonalData;
import com.ats.privacy.application.contract.PersonalDataHolder;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Profile, CVs and applications. After the offers, which must be closed before their application. */
@Service
@Order(2)
public class CandidatePersonalData implements PersonalDataHolder {

    private static final String ACTOR = "privacy";

    private final CandidateDataStore store;
    private final CandidateRepository candidateRepository;
    private final JobApplicationRepository applicationRepository;
    private final CvRepository cvRepository;
    private final CvFileStorage cvFileStorage;
    private final ApplicationWorkflow workflow;
    private final SkillCatalog skillCatalog;
    private final JobDirectory jobs;
    private final CandidateClock clock;

    public CandidatePersonalData(CandidateDataStore store, CandidateRepository candidateRepository,
                                 JobApplicationRepository applicationRepository, CvRepository cvRepository,
                                 CvFileStorage cvFileStorage, ApplicationWorkflow workflow, SkillCatalog skillCatalog,
                                 JobDirectory jobs, CandidateClock clock) {
        this.store = store;
        this.candidateRepository = candidateRepository;
        this.applicationRepository = applicationRepository;
        this.cvRepository = cvRepository;
        this.cvFileStorage = cvFileStorage;
        this.workflow = workflow;
        this.skillCatalog = skillCatalog;
        this.jobs = jobs;
        this.clock = clock;
    }

    /** Evaluation notes and reasons are internal, so they are not part of the copy. */
    @Override
    public PersonalData export(Subject subject) {
        Candidate candidate = candidateRepository.findById(subject.candidateId()).orElseThrow();
        List<Cv> cvs = cvRepository.findByCandidateId(candidate.getId());
        Map<String, byte[]> files = new LinkedHashMap<>();
        cvs.forEach(cv -> files.put("cv-" + cv.getId() + "-" + cv.getFileName(),
                cvFileStorage.load(cv.getStorageKey())));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("fullName", candidate.getFullName());
        data.put("email", candidate.getEmail());
        data.put("phone", candidate.getPhone());
        data.put("source", candidate.getSource());
        data.put("createdAt", candidate.getCreatedAt());
        data.put("skills", skillCatalog.findByIds(candidate.getSkillIds()).values().stream().map(SkillInfo::name)
                .sorted().toList());
        data.put("experienceYears", ExperienceYears.ofMonths(candidate.getExperienceMonths()));
        data.put("cvs", cvs.stream().map(CandidatePersonalData::describe).toList());
        data.put("applications", subject.applicationIds().stream()
                .map(id -> describe(applicationRepository.findById(id).orElseThrow())).toList());
        return new PersonalData("profile", data, files);
    }

    private static Map<String, Object> describe(Cv cv) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("fileName", cv.getFileName());
        data.put("uploadedAt", cv.getUploadedAt());
        data.put("extractedData", cv.getParsedData());
        return data;
    }

    private Map<String, Object> describe(JobApplication application) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("applicationCode",
                JobApplication.code(application.getId(), application.getAppliedAt(), clock.zone()));
        data.put("job", jobs.findById(application.getJobId()).map(JobInfo::title).orElse(null));
        data.put("appliedAt", application.getAppliedAt());
        data.put("coverLetter", application.getCoverLetter());
        data.put("status", application.getStatus());
        return data;
    }

    /** No rejection letter goes out (UC-01.14, step 5). */
    @Override
    public void erase(Subject subject, Instant now) {
        for (Long id : subject.applicationIds()) {
            JobApplication application = applicationRepository.findById(id).orElseThrow();
            if (application.closeForErasure(ACTOR, now)) {
                workflow.saveSilently(application);
            }
        }
        store.anonymise(subject.candidateId(), now);
    }

    @Override
    public boolean deleteFiles(Subject subject) {
        boolean done = true;
        for (Map.Entry<Long, String> file : store.findFilesToDelete(subject.candidateId()).entrySet()) {
            if (cvFileStorage.delete(file.getValue())) {
                store.forgetFile(file.getKey());
            } else {
                done = false;
            }
        }
        return done;
    }
}
