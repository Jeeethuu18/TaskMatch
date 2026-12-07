package com.taskmatch.skill;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.skill.dto.SkillResponse;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class SkillService {

    private final SkillRepository skillRepository;

    public SkillService(SkillRepository skillRepository) {
        this.skillRepository = skillRepository;
    }

    @Transactional(readOnly = true)
    public List<SkillResponse> getAllSkills() {
        return skillRepository.findAll(Sort.by(Sort.Direction.ASC, "name"))
                .stream()
                .map(SkillResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public SkillResponse getSkillById(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("Skill ID must not be null");
        }
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with ID: " + id));
        return SkillResponse.from(skill);
    }
}
