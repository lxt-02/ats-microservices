package com.ats.interview.application.usecase;

import com.ats.interview.application.contract.TemplateFile;
import com.ats.interview.application.port.out.InterviewFileStorage;
import com.ats.interview.application.port.out.SpreadsheetReader;
import com.ats.interview.application.response.FileDownload;
import com.ats.interview.application.response.InterviewTemplateResponse;
import com.ats.interview.application.service.InterviewAssembler;
import com.ats.interview.application.service.InterviewClock;
import com.ats.interview.application.service.InterviewLoader;
import com.ats.interview.application.service.SpreadsheetFiles;
import com.ats.interview.domain.aggregate.InterviewTemplate;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.repository.InterviewTemplateRepository;
import com.ats.interview.domain.service.InterviewNotesFormat;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * UC-04.6 Manage Interview Notes Templates: the admin uploads .xlsx templates, which must contain every required
 * field (BRULE-03); recruiters pick an active one when scheduling a Technical Interview.
 */
@Service
public class ManageInterviewTemplatesUseCase {

    private static final String TEMPLATE_FOLDER = "templates";

    private final InterviewTemplateRepository templateRepository;
    private final InterviewLoader loader;
    private final SpreadsheetReader spreadsheetReader;
    private final InterviewFileStorage fileStorage;
    private final InterviewClock clock;

    public ManageInterviewTemplatesUseCase(InterviewTemplateRepository templateRepository, InterviewLoader loader,
                                           SpreadsheetReader spreadsheetReader, InterviewFileStorage fileStorage,
                                           InterviewClock clock) {
        this.templateRepository = templateRepository;
        this.loader = loader;
        this.spreadsheetReader = spreadsheetReader;
        this.fileStorage = fileStorage;
        this.clock = clock;
    }

    @Transactional
    public InterviewTemplateResponse upload(String name, String fileName, byte[] content, String actor) {
        SpreadsheetFiles.check(fileName, content);
        List<String> missing = InterviewNotesFormat.missingFields(spreadsheetReader.readFields(content));
        if (!missing.isEmpty()) {
            throw InterviewRuleViolation.templateMissingFields(missing);
        }
        String key = fileStorage.store(TEMPLATE_FOLDER, content);
        return InterviewAssembler.toResponse(templateRepository.save(InterviewTemplate.upload(name,
                SpreadsheetFiles.safeName(fileName), key, content.length, actor, clock.now())));
    }

    @Transactional(readOnly = true)
    public List<InterviewTemplateResponse> list(Boolean active) {
        return templateRepository.findAll(active).stream().map(InterviewAssembler::toResponse).toList();
    }

    @Transactional
    public InterviewTemplateResponse update(Long id, String name, boolean active, String actor) {
        InterviewTemplate template = loader.template(id);
        template.update(name, active, actor, clock.now());
        return InterviewAssembler.toResponse(templateRepository.save(template));
    }

    @Transactional(readOnly = true)
    public FileDownload download(Long id) {
        InterviewTemplate template = loader.template(id);
        return new FileDownload(template.getFileName(), TemplateFile.CONTENT_TYPE,
                fileStorage.load(template.getStorageKey()));
    }
}
