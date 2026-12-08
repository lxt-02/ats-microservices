package com.ats.interview.infrastructure.persistence.repository;

import com.ats.interview.domain.aggregate.InterviewTemplate;
import com.ats.interview.domain.repository.InterviewTemplateRepository;
import com.ats.interview.infrastructure.persistence.mapper.InterviewTemplateMyBatisMapper;
import com.ats.interview.infrastructure.persistence.record.InterviewTemplateRecord;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class MyBatisInterviewTemplateRepository implements InterviewTemplateRepository {

    private final InterviewTemplateMyBatisMapper mapper;

    public MyBatisInterviewTemplateRepository(InterviewTemplateMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public InterviewTemplate save(InterviewTemplate template) {
        InterviewTemplateRecord record = new InterviewTemplateRecord();
        record.setId(template.getId());
        record.setTemplateName(template.getName());
        record.setFileName(template.getFileName());
        record.setStorageKey(template.getStorageKey());
        record.setSizeBytes(template.getSizeBytes());
        record.setActive(template.isActive());
        record.setCreatedAt(template.getCreatedAt());
        record.setCreatedBy(template.getCreatedBy());
        record.setUpdatedAt(template.getUpdatedAt());
        record.setUpdatedBy(template.getUpdatedBy());
        if (record.getId() == null) {
            mapper.insert(record);
        } else {
            mapper.update(record);
        }
        return toDomain(mapper.findActiveById(record.getId()));
    }

    @Override
    public Optional<InterviewTemplate> findById(Long id) {
        return Optional.ofNullable(mapper.findActiveById(id)).map(MyBatisInterviewTemplateRepository::toDomain);
    }

    @Override
    public List<InterviewTemplate> findAll(Boolean active) {
        return mapper.findAll(active).stream().map(MyBatisInterviewTemplateRepository::toDomain).toList();
    }

    private static InterviewTemplate toDomain(InterviewTemplateRecord record) {
        return InterviewTemplate.restore(record.getId(), record.getTemplateName(), record.getFileName(),
                record.getStorageKey(), record.getSizeBytes() == null ? 0 : record.getSizeBytes(),
                Boolean.TRUE.equals(record.getActive()), record.getCreatedAt(), record.getCreatedBy(),
                record.getUpdatedAt(), record.getUpdatedBy());
    }
}
