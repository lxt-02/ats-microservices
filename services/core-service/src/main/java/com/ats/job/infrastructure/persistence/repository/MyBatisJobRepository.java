package com.ats.job.infrastructure.persistence.repository;

import com.ats.job.domain.aggregate.Job;
import com.ats.job.domain.repository.JobRepository;
import com.ats.job.infrastructure.persistence.converter.JobPersistenceConverter;
import com.ats.job.infrastructure.persistence.mapper.JobMyBatisMapper;
import com.ats.job.infrastructure.persistence.record.JobRecord;
import com.ats.job.infrastructure.persistence.view.JobSkillView;
import com.ats.shared.exception.ConflictException;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class MyBatisJobRepository implements JobRepository {

    private final JobMyBatisMapper mapper;

    public MyBatisJobRepository(JobMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Job save(Job job) {
        JobRecord record = JobPersistenceConverter.toRecord(job);
        if (record.getId() == null) {
            mapper.insert(record);
        } else {
            if (mapper.update(record) == 0) {
                throw new ConflictException("This job was changed by someone else. Reload it and try again.");
            }
            record.setVersion(record.getVersion() + 1);
            mapper.deleteSkills(record.getId());
        }
        if (!job.getSkillIds().isEmpty()) {
            mapper.insertSkills(record.getId(), job.getSkillIds(), job.getDetails().preferredSkillIds());
        }
        return JobPersistenceConverter.toAggregate(record, job.getSkillIds(), job.getDetails().preferredSkillIds());
    }

    @Override
    public boolean reserveOpening(Long id) {
        return mapper.reserveOpening(id) == 1;
    }

    @Override
    public boolean releaseOpening(Long id) {
        return mapper.releaseOpening(id) == 1;
    }

    @Override
    public boolean fillOpening(Long id) {
        return mapper.fillOpening(id) == 1;
    }

    @Override
    public Optional<Job> findById(Long id) {
        return mapper.findActiveById(id).map(record -> toAggregates(List.of(record)).get(0));
    }

    @Override
    public List<Job> findByIds(Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : toAggregates(mapper.findActiveByIds(ids));
    }

    @Override
    public List<Job> findPublishedWithDeadlineOnOrBefore(LocalDate date) {
        return toAggregates(mapper.findPublishedWithDeadlineOnOrBefore(date));
    }

    private List<Job> toAggregates(List<JobRecord> records) {
        if (records.isEmpty()) {
            return List.of();
        }
        Map<Long, List<JobSkillView>> skills = mapper
                .findSkillLevelsByJobIds(records.stream().map(JobRecord::getId).toList()).stream()
                .collect(Collectors.groupingBy(JobSkillView::getJobId));
        return records.stream()
                .map(record -> toAggregate(record, skills.getOrDefault(record.getId(), List.of())))
                .toList();
    }

    private static Job toAggregate(JobRecord record, List<JobSkillView> skills) {
        return JobPersistenceConverter.toAggregate(record,
                skills.stream().map(JobSkillView::getSkillId).collect(Collectors.toSet()),
                skills.stream().filter(JobSkillView::isPreferred).map(JobSkillView::getSkillId)
                        .collect(Collectors.toSet()));
    }
}
