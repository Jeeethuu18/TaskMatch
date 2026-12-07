package com.taskmatch.project;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class ProjectRepositoryTest {

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private UserRepository userRepository;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private User manager1;
    private User manager2;

    @BeforeEach
    void setUp() {
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        manager1 = userRepository.saveAndFlush(new User("manager1@example.com", "Password123!", Role.MANAGER));
        manager2 = userRepository.saveAndFlush(new User("manager2@example.com", "Password123!", Role.MANAGER));
    }

    @Nested
    @DisplayName("Persistence & Creation Tests")
    class PersistenceTests {

        @Test
        @DisplayName("Should persist Project successfully with generated ID, default status, and timestamps")
        void shouldPersistProjectSuccessfully() {
            Project project = new Project(
                    "Cloud Migration",
                    "Migrate on-prem infrastructure to cloud.",
                    manager1
            );

            Project saved = projectRepository.saveAndFlush(project);

            assertThat(saved.getId()).isNotNull();
            assertThat(saved.getName()).isEqualTo("Cloud Migration");
            assertThat(saved.getDescription()).isEqualTo("Migrate on-prem infrastructure to cloud.");
            assertThat(saved.getStatus()).isEqualTo(ProjectStatus.PLANNING);
            assertThat(saved.getManager().getId()).isEqualTo(manager1.getId());
            assertThat(saved.getStartDate()).isNull();
            assertThat(saved.getTargetEndDate()).isNull();
            assertThat(saved.getCreatedAt()).isNotNull();
            assertThat(saved.getUpdatedAt()).isNotNull();
            assertThat(saved.getCreatedAt()).isBeforeOrEqualTo(LocalDateTime.now());
            assertThat(saved.getUpdatedAt()).isBeforeOrEqualTo(LocalDateTime.now());
        }

        @Test
        @DisplayName("Should persist Project with explicit status, start date, and target end date")
        void shouldPersistProjectWithFullFields() {
            LocalDate startDate = LocalDate.of(2026, 11, 1);
            LocalDate targetEndDate = LocalDate.of(2027, 4, 30);

            Project project = new Project(
                    "AI Integration Platform",
                    "Core platform architecture enhancements.",
                    manager1,
                    ProjectStatus.ACTIVE,
                    startDate,
                    targetEndDate
            );

            Project saved = projectRepository.saveAndFlush(project);

            assertThat(saved.getId()).isNotNull();
            assertThat(saved.getName()).isEqualTo("AI Integration Platform");
            assertThat(saved.getDescription()).isEqualTo("Core platform architecture enhancements.");
            assertThat(saved.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
            assertThat(saved.getStartDate()).isEqualTo(startDate);
            assertThat(saved.getTargetEndDate()).isEqualTo(targetEndDate);
            assertThat(saved.getCreatedAt()).isNotNull();
            assertThat(saved.getUpdatedAt()).isNotNull();
        }

        @Test
        @DisplayName("Should persist all ProjectStatus enum values correctly as STRING")
        void shouldPersistAllProjectStatusValues() {
            for (ProjectStatus status : ProjectStatus.values()) {
                Project project = new Project(
                        "Project for " + status.name(),
                        "Description for " + status.name(),
                        manager1,
                        status,
                        null,
                        null
                );
                Project saved = projectRepository.saveAndFlush(project);

                Optional<Project> retrieved = projectRepository.findById(saved.getId());
                assertThat(retrieved).isPresent();
                assertThat(retrieved.get().getStatus()).isEqualTo(status);
            }
        }
    }

    @Nested
    @DisplayName("Audit Timestamp Tests")
    class AuditTimestampTests {

        @Test
        @DisplayName("Should update updatedAt on modification while createdAt remains unchanged")
        void shouldUpdateTimestampOnModification() throws InterruptedException {
            Project project = new Project("Initial Name", "Initial Description", manager1);
            Project saved = projectRepository.saveAndFlush(project);

            LocalDateTime initialCreatedAt = saved.getCreatedAt();
            LocalDateTime initialUpdatedAt = saved.getUpdatedAt();

            assertThat(initialCreatedAt).isNotNull();
            assertThat(initialUpdatedAt).isNotNull();

            // Temporal separation
            Thread.sleep(50);

            saved.setName("Updated Project Name");
            saved.setStatus(ProjectStatus.ACTIVE);
            saved.setDescription("Updated Description");
            Project updated = projectRepository.saveAndFlush(saved);

            assertThat(updated.getName()).isEqualTo("Updated Project Name");
            assertThat(updated.getStatus()).isEqualTo(ProjectStatus.ACTIVE);
            assertThat(updated.getCreatedAt()).isEqualTo(initialCreatedAt);
            assertThat(updated.getUpdatedAt()).isAfter(initialUpdatedAt);
        }
    }

    @Nested
    @DisplayName("Finder & Query Method Tests")
    class QueryMethodTests {

        @Test
        @DisplayName("Should find projects by managerId")
        void shouldFindByManagerId() {
            projectRepository.saveAndFlush(new Project("Project Alpha", "Alpha Desc", manager1));
            projectRepository.saveAndFlush(new Project("Project Beta", "Beta Desc", manager1));
            projectRepository.saveAndFlush(new Project("Project Gamma", "Gamma Desc", manager2));

            List<Project> manager1Projects = projectRepository.findByManagerId(manager1.getId());
            List<Project> manager2Projects = projectRepository.findByManagerId(manager2.getId());
            List<Project> nonExistentManagerProjects = projectRepository.findByManagerId(99999L);

            assertThat(manager1Projects).hasSize(2)
                    .extracting(Project::getName)
                    .containsExactlyInAnyOrder("Project Alpha", "Project Beta");
            assertThat(manager2Projects).hasSize(1)
                    .extracting(Project::getName)
                    .containsExactly("Project Gamma");
            assertThat(nonExistentManagerProjects).isEmpty();
        }

        @Test
        @DisplayName("Should find projects by status")
        void shouldFindByStatus() {
            projectRepository.saveAndFlush(new Project("P1", "Desc", manager1, ProjectStatus.PLANNING, null, null));
            projectRepository.saveAndFlush(new Project("P2", "Desc", manager1, ProjectStatus.ACTIVE, null, null));
            projectRepository.saveAndFlush(new Project("P3", "Desc", manager2, ProjectStatus.ACTIVE, null, null));
            projectRepository.saveAndFlush(new Project("P4", "Desc", manager2, ProjectStatus.COMPLETED, null, null));

            List<Project> planningProjects = projectRepository.findByStatus(ProjectStatus.PLANNING);
            List<Project> activeProjects = projectRepository.findByStatus(ProjectStatus.ACTIVE);
            List<Project> onHoldProjects = projectRepository.findByStatus(ProjectStatus.ON_HOLD);

            assertThat(planningProjects).hasSize(1).extracting(Project::getName).containsExactly("P1");
            assertThat(activeProjects).hasSize(2).extracting(Project::getName).containsExactlyInAnyOrder("P2", "P3");
            assertThat(onHoldProjects).isEmpty();
        }

        @Test
        @DisplayName("Should retrieve project with manager eagerly using findByIdWithManager")
        void shouldFindByIdWithManager() {
            Project project = projectRepository.saveAndFlush(
                    new Project("Eager Fetch Project", "Desc", manager1)
            );

            Optional<Project> retrieved = projectRepository.findByIdWithManager(project.getId());

            assertThat(retrieved).isPresent();
            assertThat(retrieved.get().getName()).isEqualTo("Eager Fetch Project");
            assertThat(retrieved.get().getManager().getEmail()).isEqualTo("manager1@example.com");
            assertThat(retrieved.get().getManager().getRole()).isEqualTo(Role.MANAGER);
        }

        @Test
        @DisplayName("Should retrieve all projects with manager eagerly using findAllWithManager")
        void shouldFindAllWithManager() {
            projectRepository.saveAndFlush(new Project("P1", "Desc", manager1));
            projectRepository.saveAndFlush(new Project("P2", "Desc", manager2));

            List<Project> projects = projectRepository.findAllWithManager();

            assertThat(projects).hasSize(2);
            for (Project p : projects) {
                assertThat(p.getManager()).isNotNull();
                assertThat(p.getManager().getEmail()).isNotBlank();
            }
        }

        @Test
        @DisplayName("Should find projects by managerId with manager eager fetch")
        void shouldFindByManagerIdWithManager() {
            projectRepository.saveAndFlush(new Project("P1", "Desc", manager1));
            projectRepository.saveAndFlush(new Project("P2", "Desc", manager2));

            List<Project> projects = projectRepository.findByManagerIdWithManager(manager1.getId());

            assertThat(projects).hasSize(1);
            assertThat(projects.get(0).getName()).isEqualTo("P1");
            assertThat(projects.get(0).getManager().getId()).isEqualTo(manager1.getId());
        }

        @Test
        @DisplayName("Should find projects by status with manager eager fetch")
        void shouldFindByStatusWithManager() {
            projectRepository.saveAndFlush(new Project("P1", "Desc", manager1, ProjectStatus.ACTIVE, null, null));
            projectRepository.saveAndFlush(new Project("P2", "Desc", manager2, ProjectStatus.PLANNING, null, null));

            List<Project> projects = projectRepository.findByStatusWithManager(ProjectStatus.ACTIVE);

            assertThat(projects).hasSize(1);
            assertThat(projects.get(0).getName()).isEqualTo("P1");
            assertThat(projects.get(0).getManager().getId()).isEqualTo(manager1.getId());
        }
    }

    @Nested
    @DisplayName("Validation & Constraint Tests")
    class ValidationAndConstraintTests {

        @Test
        @DisplayName("Should reject blank name via Bean Validation")
        void shouldRejectBlankName() {
            Project project = new Project("   ", "Description", manager1);
            Set<ConstraintViolation<Project>> violations = validator.validate(project);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("name"));
        }

        @Test
        @DisplayName("Should reject name exceeding 150 characters via Bean Validation")
        void shouldRejectNameExceeding150Characters() {
            String longName = "A".repeat(151);
            Project project = new Project(longName, "Description", manager1);
            Set<ConstraintViolation<Project>> violations = validator.validate(project);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("name"));
        }

        @Test
        @DisplayName("Should reject null manager via Bean Validation")
        void shouldRejectNullManager() {
            Project project = new Project("Valid Name", "Description", null);
            Set<ConstraintViolation<Project>> violations = validator.validate(project);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("manager"));
        }
    }

    @Nested
    @DisplayName("Entity Contract Tests")
    class EntityContractTests {

        @Test
        @DisplayName("Should adhere to equals and hashCode contract based on ID")
        void shouldAdhereToEqualsAndHashCode() {
            Project p1 = projectRepository.saveAndFlush(new Project("Project 1", "Desc", manager1));
            Project p2 = projectRepository.saveAndFlush(new Project("Project 2", "Desc", manager1));

            Project p1Retrieved = projectRepository.findById(p1.getId()).orElseThrow();

            assertThat(p1).isEqualTo(p1Retrieved);
            assertThat(p1.hashCode()).isEqualTo(p1Retrieved.hashCode());
            assertThat(p1).isNotEqualTo(p2);
            assertThat(p1).isNotEqualTo(null);
            assertThat(p1).isNotEqualTo(new Object());

            // Project without ID
            Project unsaved1 = new Project("Unsaved", "Desc", manager1);
            Project unsaved2 = new Project("Unsaved", "Desc", manager1);
            assertThat(unsaved1).isNotEqualTo(unsaved2);
        }

        @Test
        @DisplayName("Should produce safe toString without triggering lazy loading")
        void shouldProduceSafeToString() {
            Project project = projectRepository.saveAndFlush(new Project("Safe String", "Desc", manager1));
            String str = project.toString();

            assertThat(str).contains("Safe String");
            assertThat(str).contains("status=PLANNING");
            assertThat(str).contains("managerId=" + manager1.getId());
            assertThat(str).doesNotContain("password");
        }
    }
}
