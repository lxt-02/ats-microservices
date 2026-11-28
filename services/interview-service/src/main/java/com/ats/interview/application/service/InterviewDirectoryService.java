package com.ats.interview.application.service;

import com.ats.interview.application.contract.InterviewDirectory;
import com.ats.interview.application.contract.InterviewInfo;
import com.ats.interview.application.contract.TemplateFile;
import com.ats.interview.application.port.out.InterviewFileStorage;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.interview.domain.repository.InterviewTemplateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class InterviewDirectoryService implements InterviewDirectory {

    private final InterviewRepository interviewRepository;
    private final InterviewTemplateRepository templateRepository;
    private final InterviewFileStorage fileStorage;

    public InterviewDirectoryService(InterviewRepository interviewRepository,
                                     InterviewTemplateRepository templateRepository,
                                     InterviewFileStorage fileStorage) {
        this.interviewRepository = interviewRepository;
        this.templateRepository = templateRepository;
        this.fileStorage = fileStorage;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InterviewInfo> findById(Long interviewId) {
        return interviewRepository.findById(interviewId).map(InterviewAssembler::toInfo);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewInfo> findByApplicationId(Long applicationId) {
        return interviewRepository.findByApplicationId(applicationId).stream().map(InterviewAssembler::toInfo)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TemplateFile> loadTemplate(Long templateId) {
        return templateRepository.findById(templateId)
                .map(template -> new TemplateFile(template.getFileName(), fileStorage.load(template.getStorageKey())));
    }
}
