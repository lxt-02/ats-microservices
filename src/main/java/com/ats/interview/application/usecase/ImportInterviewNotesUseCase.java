package com.ats.interview.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.interview.application.port.out.InterviewFileStorage;
import com.ats.interview.application.port.out.SpreadsheetReader;
import com.ats.interview.application.response.FileDownload;
import com.ats.interview.application.response.InterviewResponse;
import com.ats.interview.application.service.InterviewAssembler;
import com.ats.interview.application.service.InterviewClock;
import com.ats.interview.application.service.InterviewLoader;
import com.ats.interview.application.service.SpreadsheetFiles;
import com.ats.interview.application.contract.TemplateFile;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.interview.domain.service.InterviewNotesFormat;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * UC-02.12 Import Interview Results: the completed Interview Notes Excel file the interviewer sent back by email.
 * The file must match the standard template (BRULE-03), otherwise it is rejected with every problem listed.
 * Only the job's recruiter (or an admin) imports (BRULE-01). Moving the card stays a recruiter decision.
 */
@Service
public class ImportInterviewNotesUseCase {

    private static final String NOTES_FOLDER = "notes";

    private final InterviewLoader loader;
    private final InterviewRepository interviewRepository;
    private final ApplicationDirectory applications;
    private final SpreadsheetReader spreadsheetReader;
    private final InterviewFileStorage fileStorage;
    private final InterviewAssembler assembler;
    private final InterviewClock clock;

    public ImportInterviewNotesUseCase(InterviewLoader loader, InterviewRepository interviewRepository,
                                       ApplicationDirectory applications, SpreadsheetReader spreadsheetReader,
                                       InterviewFileStorage fileStorage, InterviewAssembler assembler,
                                       InterviewClock clock) {
        this.loader = loader;
        this.interviewRepository = interviewRepository;
        this.applications = applications;
        this.spreadsheetReader = spreadsheetReader;
        this.fileStorage = fileStorage;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Transactional
    public InterviewResponse execute(Long interviewId, String fileName, byte[] content, CurrentUser user) {
        Interview interview = loader.interview(interviewId);
        ApplicationInfo application = applications.ensureCanManage(interview.getApplicationId(), user);
        SpreadsheetFiles.check(fileName, content);
        Map<String, String> fields = spreadsheetReader.readFields(content);
        InterviewNotesFormat.Validation validation = InterviewNotesFormat.validate(fields, application.code());
        if (!validation.valid()) {
            throw InterviewRuleViolation.invalidNotes(validation.errors());
        }
        String previousKey = interview.getNotesFileKey();
        String key = fileStorage.store(NOTES_FOLDER, content);
        interview.recordNotes(validation.notes(), key, SpreadsheetFiles.safeName(fileName), user.actor(),
                clock.now());
        Interview saved = interviewRepository.save(interview);
        if (previousKey != null) {
            fileStorage.delete(previousKey);
        }
        return assembler.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public FileDownload downloadNotes(Long interviewId, CurrentUser user) {
        Interview interview = loader.interview(interviewId);
        applications.ensureCanView(interview.getApplicationId(), user);
        if (interview.getNotesFileKey() == null) {
            throw new ResourceNotFoundException("No Interview Notes file has been imported for this interview");
        }
        return new FileDownload(interview.getNotesFileName(), TemplateFile.CONTENT_TYPE,
                fileStorage.load(interview.getNotesFileKey()));
    }
}
