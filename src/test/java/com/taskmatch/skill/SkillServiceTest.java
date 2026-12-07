package com.taskmatch.skill;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.skill.dto.SkillResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SkillServiceTest {

    @Mock
    private SkillRepository skillRepository;

    @InjectMocks
    private SkillService skillService;

    private Skill skillJava;
    private Skill skillSpring;

    @BeforeEach
    void setUp() {
        skillJava = new Skill("Java");
        skillJava.setId(1L);

        skillSpring = new Skill("Spring Boot");
        skillSpring.setId(2L);
    }

    @Test
    @DisplayName("getAllSkills should return sorted list of SkillResponse DTOs")
    void getAllSkillsReturnsSortedList() {
        when(skillRepository.findAll(any(Sort.class))).thenReturn(List.of(skillJava, skillSpring));

        List<SkillResponse> result = skillService.getAllSkills();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getId()).isEqualTo(1L);
        assertThat(result.get(0).getName()).isEqualTo("Java");
        assertThat(result.get(1).getId()).isEqualTo(2L);
        assertThat(result.get(1).getName()).isEqualTo("Spring Boot");
        verify(skillRepository).findAll(any(Sort.class));
    }

    @Test
    @DisplayName("getSkillById should return SkillResponse when skill exists")
    void getSkillByIdSuccess() {
        when(skillRepository.findById(1L)).thenReturn(Optional.of(skillJava));

        SkillResponse result = skillService.getSkillById(1L);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getName()).isEqualTo("Java");
        verify(skillRepository).findById(1L);
    }

    @Test
    @DisplayName("getSkillById should throw ResourceNotFoundException when skill does not exist")
    void getSkillByIdNotFoundThrowsException() {
        when(skillRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> skillService.getSkillById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Skill not found with ID: 99");
    }

    @Test
    @DisplayName("getSkillById should throw IllegalArgumentException when ID is null")
    void getSkillByIdNullIdThrowsException() {
        assertThatThrownBy(() -> skillService.getSkillById(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Skill ID must not be null");
    }
}
