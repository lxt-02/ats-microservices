package com.ats.job.infrastructure.persistence.repository;

import com.ats.job.domain.aggregate.Skill;
import com.ats.job.domain.repository.SkillRepository;
import com.ats.job.infrastructure.persistence.converter.SkillPersistenceConverter;
import com.ats.job.infrastructure.persistence.mapper.SkillMyBatisMapper;
import com.ats.job.infrastructure.persistence.record.SkillRecord;
import com.ats.job.infrastructure.persistence.view.SkillNameView;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
public class MyBatisSkillRepository implements SkillRepository {

    private final SkillMyBatisMapper mapper;

    public MyBatisSkillRepository(SkillMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Skill save(Skill skill) {
        SkillRecord record = SkillPersistenceConverter.toRecord(skill);
        mapper.insert(record);
        return SkillPersistenceConverter.toAggregate(record, List.of());
    }

    @Override
    public void saveAlternativeNames(Skill skill) {
        mapper.deleteAlternativeNames(skill.getId());
        skill.getAlternativeNames().forEach(name ->
                mapper.insertAlternativeName(skill.getId(), name.toLowerCase(Locale.ROOT), name));
    }

    @Override
    public Optional<Skill> findByNameIgnoreCase(String name) {
        return mapper.findActiveByLowerName(name.trim().toLowerCase(Locale.ROOT))
                .map(record -> toAggregates(List.of(record)).getFirst());
    }

    @Override
    public List<Skill> findAll() {
        return toAggregates(mapper.findAllActive());
    }

    @Override
    public List<Skill> findByIds(Collection<Long> ids) {
        return ids.isEmpty() ? List.of() : toAggregates(mapper.findActiveByIds(ids));
    }

    @Override
    public Set<Long> findExistingIds(Collection<Long> ids) {
        return findByIds(ids).stream().map(Skill::getId).collect(Collectors.toSet());
    }

    private List<Skill> toAggregates(List<SkillRecord> records) {
        if (records.isEmpty()) {
            return List.of();
        }
        Map<Long, List<String>> names = mapper
                .findAlternativeNames(records.stream().map(SkillRecord::getId).toList()).stream()
                .collect(Collectors.groupingBy(SkillNameView::getSkillId,
                        Collectors.mapping(SkillNameView::getAlternativeName, Collectors.toList())));
        return records.stream().map(record -> SkillPersistenceConverter.toAggregate(record,
                names.getOrDefault(record.getId(), List.of()))).toList();
    }
}
