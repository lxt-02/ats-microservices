package com.ats.job.application.usecase;

import com.ats.job.application.response.SkillResponse;
import com.ats.job.domain.aggregate.Skill;
import com.ats.job.domain.repository.SkillRepository;
import com.ats.shared.exception.ConflictException;
import com.ats.shared.exception.ResourceNotFoundException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** SRS 3.9.2: alternative names of a skill (ReactJS for React). CVs that are parsed from now on use them. */
@Service
public class ChangeSkillNamesUseCase {

    private final SkillRepository skillRepository;

    public ChangeSkillNamesUseCase(SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    @Transactional
    public SkillResponse execute(Long skillId, List<String> names) {
        Skill skill = skillRepository.findByIds(List.of(skillId)).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found: " + skillId));
        skill.changeAlternativeNames(names);
        for (String name : skill.getAlternativeNames()) {
            skillRepository.findByNameIgnoreCase(name).filter(other -> !other.getId().equals(skillId))
                    .ifPresent(other -> {
                        throw new ConflictException(name + " is already used by the skill " + other.getName());
                    });
        }
        try {
            skillRepository.saveAlternativeNames(skill);
        } catch (DuplicateKeyException ex) {
            throw new ConflictException("One of these names has just been used for another skill");
        }
        return SkillResponse.from(skill);
    }
}
