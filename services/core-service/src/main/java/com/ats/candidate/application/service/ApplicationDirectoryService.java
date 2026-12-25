package com.ats.candidate.application.service;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.candidate.application.contract.CvFile;
import com.ats.candidate.application.port.out.CvFileStorage;
import com.ats.candidate.domain.aggregate.Candidate;
import com.ats.candidate.domain.aggregate.Cv;
import com.ats.candidate.domain.aggregate.EvaluationNote;
import com.ats.candidate.domain.aggregate.JobApplication;
import com.ats.candidate.domain.aggregate.PipelineStage;
import com.ats.candidate.domain.enums.ApplicationStatus;
import com.ats.candidate.domain.enums.CvFileType;
import com.ats.candidate.domain.enums.NoteType;
import com.ats.candidate.domain.repository.CandidateRepository;
import com.ats.candidate.domain.repository.CvRepository;
import com.ats.candidate.domain.repository.EvaluationNoteRepository;
import com.ats.candidate.domain.repository.JobApplicationRepository;
import com.ats.candidate.domain.repository.PipelineStageRepository;
import com.ats.candidate.domain.valueobject.HiringDecision;
import com.ats.candidate.domain.valueobject.ParsedCvData;
import com.ats.job.application.contract.SkillCatalog;
import com.ats.job.application.contract.SkillInfo;
import com.ats.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ApplicationDirectoryService implements ApplicationDirectory {

    private static final int MAX_EXPERIENCE_LINES = 5;

    private final JobApplicationRepository applicationRepository;
    private final CandidateRepository candidateRepository;
    private final CvRepository cvRepository;
    private final PipelineStageRepository stageRepository;
    private final EvaluationNoteRepository noteRepository;
    private final CvFileStorage cvFileStorage;
    private final SkillCatalog skillCatalog;
    private final CandidateAccessPolicy accessPolicy;
    private final ApplicationWorkflow workflow;
    private final CandidateClock clock;

    public ApplicationDirectoryService(JobApplicationRepository applicationRepository,
                                       CandidateRepository candidateRepository, CvRepository cvRepository,
                                       PipelineStageRepository stageRepository,
                                       EvaluationNoteRepository noteRepository, CvFileStorage cvFileStorage,
                                       SkillCatalog skillCatalog, CandidateAccessPolicy accessPolicy,
                                       ApplicationWorkflow workflow, CandidateClock clock) {
        this.applicationRepository = applicationRepository;
        this.candidateRepository = candidateRepository;
        this.cvRepository = cvRepository;
        this.stageRepository = stageRepository;
        this.noteRepository = noteRepository;
        this.cvFileStorage = cvFileStorage;
        this.skillCatalog = skillCatalog;
        this.accessPolicy = accessPolicy;
        this.workflow = workflow;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ApplicationInfo> findById(Long applicationId) {
        return applicationRepository.findById(applicationId).map(application -> toInfo(application, stageNames()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, ApplicationInfo> findByIds(Collection<Long> applicationIds) {
        Map<ApplicationStatus, String> stageNames = stageNames();
        Map<Long, ApplicationInfo> result = new LinkedHashMap<>();
        for (Long id : applicationIds == null ? List.<Long>of() : applicationIds.stream().distinct().toList()) {
            applicationRepository.findById(id).ifPresent(application ->
                    result.put(id, toInfo(application, stageNames)));
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Long> findAssignedTeam(Long applicationId) {
        return applicationRepository.findById(applicationId).map(JobApplication::getHiringDecision)
                .map(HiringDecision::assignedDepartmentId);
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationInfo ensureCanManage(Long applicationId, CurrentUser user) {
        JobApplication application = workflow.load(applicationId);
        accessPolicy.ensureCanManageJob(application.getJobId(), user);
        return toInfo(application, stageNames());
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationInfo ensureCanView(Long applicationId, CurrentUser user) {
        JobApplication application = workflow.load(applicationId);
        accessPolicy.ensureCanAccessJob(application.getJobId(), user);
        return toInfo(application, stageNames());
    }

    @Override
    @Transactional
    public ApplicationInfo moveTo(Long applicationId, String targetStatus, String note, String actor) {
        JobApplication application = workflow.load(applicationId);
        application.moveTo(ApplicationStatus.valueOf(targetStatus), note, actor, clock.now());
        return toInfo(workflow.save(application), stageNames());
    }

    @Override
    @Transactional
    public void addNote(Long applicationId, Long authorId, String content) {
        workflow.load(applicationId);
        // The caller puts its own words in front of a comment that may already have the maximum length
        String fitting = content != null && content.length() > EvaluationNote.MAX_LENGTH
                ? content.substring(0, EvaluationNote.MAX_LENGTH) : content;
        noteRepository.save(EvaluationNote.write(applicationId, authorId, NoteType.PRE_SCREEN, fitting, clock.now()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CvFile> loadCv(Long applicationId) {
        JobApplication application = workflow.load(applicationId);
        if (application.getCvId() == null) {
            return Optional.empty();
        }
        return cvRepository.findById(application.getCvId())
                .map(cv -> new CvFile(cv.getFileName(), contentType(cv), cvFileStorage.load(cv.getStorageKey())));
    }

    private ApplicationInfo toInfo(JobApplication application, Map<ApplicationStatus, String> stageNames) {
        Candidate candidate = candidateRepository.findById(application.getCandidateId()).orElse(null);
        if (candidate == null) {
            return erased(application, stageNames);
        }
        List<String> skills = skillCatalog.findByIds(candidate.getSkillIds()).values().stream()
                .map(SkillInfo::name).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        List<String> experience = application.getCvId() == null ? List.of() : cvRepository.findById(application.getCvId())
                .map(Cv::getParsedData)
                .map(ParsedCvData::experience)
                .map(lines -> lines.stream().limit(MAX_EXPERIENCE_LINES).toList())
                .orElse(List.of());
        return new ApplicationInfo(application.getId(),
                JobApplication.code(application.getId(), application.getAppliedAt(), clock.zone()),
                application.getJobId(), candidate.getId(), candidate.getFullName(), candidate.getEmail(),
                candidate.getPhone(), application.getCvId(), application.getStatus().name(),
                stageNames.getOrDefault(application.getStatus(), application.getStatus().name()),
                application.getAppliedAt(), skills, experience);
    }

    /** BRULE-28: the history of the application stays, without the person. */
    private ApplicationInfo erased(JobApplication application, Map<ApplicationStatus, String> stageNames) {
        return new ApplicationInfo(application.getId(),
                JobApplication.code(application.getId(), application.getAppliedAt(), clock.zone()),
                application.getJobId(), application.getCandidateId(), "Erased candidate", null, null, null,
                application.getStatus().name(),
                stageNames.getOrDefault(application.getStatus(), application.getStatus().name()),
                application.getAppliedAt(), List.of(), List.of());
    }

    private Map<ApplicationStatus, String> stageNames() {
        return stageRepository.findAll().stream()
                .collect(Collectors.toMap(PipelineStage::getStatus, PipelineStage::getName, (a, b) -> a));
    }

    private static String contentType(Cv cv) {
        return cv.getFileType() == CvFileType.DOCX
                ? "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                : "application/pdf";
    }
}
