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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class ProjectMembershipRepositoryTest {

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private User manager;
    private User employee1;
    private User employee2;
    private Project project1;
    private Project project2;

    @BeforeEach
    void setUp() {
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        manager = userRepository.saveAndFlush(new User("manager.pm@example.com", "Password123!", Role.MANAGER));
        employee1 = userRepository.saveAndFlush(new User("employee1.pm@example.com", "Password123!", Role.EMPLOYEE));
        employee2 = userRepository.saveAndFlush(new User("employee2.pm@example.com", "Password123!", Role.EMPLOYEE));

        project1 = projectRepository.saveAndFlush(new Project("Project Alpha", "Alpha description", manager));
        project2 = projectRepository.saveAndFlush(new Project("Project Beta", "Beta description", manager));
    }

    @Nested
    @DisplayName("Persistence & Creation Tests")
    class PersistenceTests {

        @Test
        @DisplayName("Should persist ProjectMembership successfully with generated ID and timestamps")
        void shouldPersistProjectMembershipSuccessfully() {
            ProjectMembership membership = new ProjectMembership(project1, employee1, ProjectMembershipRole.LEAD);

            ProjectMembership saved = projectMembershipRepository.saveAndFlush(membership);

            assertThat(saved.getId()).isNotNull();
            assertThat(saved.getProject().getId()).isEqualTo(project1.getId());
            assertThat(saved.getEmployee().getId()).isEqualTo(employee1.getId());
            assertThat(saved.getMembershipRole()).isEqualTo(ProjectMembershipRole.LEAD);
            assertThat(saved.getJoinedAt()).isNotNull();
            assertThat(saved.getCreatedAt()).isNotNull();
            assertThat(saved.getUpdatedAt()).isNotNull();
            assertThat(saved.getJoinedAt()).isBeforeOrEqualTo(LocalDateTime.now());
            assertThat(saved.getCreatedAt()).isBeforeOrEqualTo(LocalDateTime.now());
        }

        @Test
        @DisplayName("Should persist all ProjectMembershipRole values correctly as STRING")
        void shouldPersistAllMembershipRoles() {
            User empA = userRepository.saveAndFlush(new User("empa@example.com", "Password123!", Role.EMPLOYEE));
            User empB = userRepository.saveAndFlush(new User("empb@example.com", "Password123!", Role.EMPLOYEE));
            User empC = userRepository.saveAndFlush(new User("empc@example.com", "Password123!", Role.EMPLOYEE));

            ProjectMembership mLead = projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(project1, empA, ProjectMembershipRole.LEAD)
            );
            ProjectMembership mMember = projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(project1, empB, ProjectMembershipRole.MEMBER)
            );
            ProjectMembership mContributor = projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(project1, empC, ProjectMembershipRole.CONTRIBUTOR)
            );

            assertThat(projectMembershipRepository.findById(mLead.getId()).orElseThrow().getMembershipRole())
                    .isEqualTo(ProjectMembershipRole.LEAD);
            assertThat(projectMembershipRepository.findById(mMember.getId()).orElseThrow().getMembershipRole())
                    .isEqualTo(ProjectMembershipRole.MEMBER);
            assertThat(projectMembershipRepository.findById(mContributor.getId()).orElseThrow().getMembershipRole())
                    .isEqualTo(ProjectMembershipRole.CONTRIBUTOR);
        }
    }

    @Nested
    @DisplayName("Unique Constraint & Membership Relationship Tests")
    class ConstraintTests {

        @Test
        @DisplayName("Should enforce uk_project_employee unique constraint rejecting duplicate project-employee pair")
        void shouldRejectDuplicateProjectMembership() {
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee1, ProjectMembershipRole.MEMBER));

            assertThatThrownBy(() -> {
                projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee1, ProjectMembershipRole.LEAD));
            }).isInstanceOf(DataIntegrityViolationException.class);
        }

        @Test
        @DisplayName("Should allow multiple different employees to belong to the same project")
        void shouldAllowMultipleEmployeesOnSameProject() {
            ProjectMembership m1 = projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(project1, employee1, ProjectMembershipRole.LEAD)
            );
            ProjectMembership m2 = projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(project1, employee2, ProjectMembershipRole.MEMBER)
            );

            assertThat(m1.getId()).isNotNull();
            assertThat(m2.getId()).isNotNull();
            assertThat(m1.getId()).isNotEqualTo(m2.getId());
            assertThat(m1.getProject().getId()).isEqualTo(m2.getProject().getId());
        }

        @Test
        @DisplayName("Should allow the same employee to belong to different projects")
        void shouldAllowSameEmployeeOnMultipleProjects() {
            ProjectMembership m1 = projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(project1, employee1, ProjectMembershipRole.MEMBER)
            );
            ProjectMembership m2 = projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(project2, employee1, ProjectMembershipRole.LEAD)
            );

            assertThat(m1.getId()).isNotNull();
            assertThat(m2.getId()).isNotNull();
            assertThat(m1.getId()).isNotEqualTo(m2.getId());
            assertThat(m1.getEmployee().getId()).isEqualTo(m2.getEmployee().getId());
        }
    }

    @Nested
    @DisplayName("Query & Finder Method Tests")
    class QueryMethodTests {

        @Test
        @DisplayName("Should find memberships by projectId")
        void shouldFindByProjectId() {
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee1, ProjectMembershipRole.LEAD));
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee2, ProjectMembershipRole.MEMBER));
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project2, employee1, ProjectMembershipRole.CONTRIBUTOR));

            List<ProjectMembership> project1Members = projectMembershipRepository.findByProjectId(project1.getId());
            List<ProjectMembership> project2Members = projectMembershipRepository.findByProjectId(project2.getId());
            List<ProjectMembership> nonExistent = projectMembershipRepository.findByProjectId(99999L);

            assertThat(project1Members).hasSize(2)
                    .extracting(pm -> pm.getEmployee().getId())
                    .containsExactlyInAnyOrder(employee1.getId(), employee2.getId());
            assertThat(project2Members).hasSize(1)
                    .extracting(pm -> pm.getEmployee().getId())
                    .containsExactly(employee1.getId());
            assertThat(nonExistent).isEmpty();
        }

        @Test
        @DisplayName("Should find memberships by employeeId")
        void shouldFindByEmployeeId() {
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee1, ProjectMembershipRole.LEAD));
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project2, employee1, ProjectMembershipRole.CONTRIBUTOR));
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project2, employee2, ProjectMembershipRole.MEMBER));

            List<ProjectMembership> emp1Memberships = projectMembershipRepository.findByEmployeeId(employee1.getId());
            List<ProjectMembership> emp2Memberships = projectMembershipRepository.findByEmployeeId(employee2.getId());
            List<ProjectMembership> nonExistent = projectMembershipRepository.findByEmployeeId(99999L);

            assertThat(emp1Memberships).hasSize(2);
            assertThat(emp2Memberships).hasSize(1);
            assertThat(nonExistent).isEmpty();
        }

        @Test
        @DisplayName("Should check existence and find by projectId and employeeId")
        void shouldCheckExistenceAndFindByProjectAndEmployee() {
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee1, ProjectMembershipRole.LEAD));

            boolean exists = projectMembershipRepository.existsByProjectIdAndEmployeeId(project1.getId(), employee1.getId());
            boolean doesNotExist = projectMembershipRepository.existsByProjectIdAndEmployeeId(project1.getId(), employee2.getId());

            assertThat(exists).isTrue();
            assertThat(doesNotExist).isFalse();

            Optional<ProjectMembership> found = projectMembershipRepository.findByProjectIdAndEmployeeId(project1.getId(), employee1.getId());
            Optional<ProjectMembership> notFound = projectMembershipRepository.findByProjectIdAndEmployeeId(project1.getId(), employee2.getId());

            assertThat(found).isPresent();
            assertThat(found.get().getMembershipRole()).isEqualTo(ProjectMembershipRole.LEAD);
            assertThat(notFound).isEmpty();
        }

        @Test
        @DisplayName("Should retrieve project roster with eager employee join fetch")
        void shouldFindByProjectIdWithEmployee() {
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee1, ProjectMembershipRole.LEAD));
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee2, ProjectMembershipRole.MEMBER));

            List<ProjectMembership> roster = projectMembershipRepository.findByProjectIdWithEmployee(project1.getId());

            assertThat(roster).hasSize(2);
            for (ProjectMembership pm : roster) {
                assertThat(pm.getEmployee()).isNotNull();
                assertThat(pm.getEmployee().getEmail()).isNotBlank();
                assertThat(pm.getEmployee().getRole()).isEqualTo(Role.EMPLOYEE);
            }
        }

        @Test
        @DisplayName("Should retrieve memberships with project and manager join fetch by employeeId")
        void shouldFindByEmployeeIdWithProjectAndManager() {
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee1, ProjectMembershipRole.LEAD));
            projectMembershipRepository.saveAndFlush(new ProjectMembership(project2, employee1, ProjectMembershipRole.MEMBER));

            List<ProjectMembership> memberships = projectMembershipRepository.findByEmployeeIdWithProjectAndManager(employee1.getId());

            assertThat(memberships).hasSize(2);
            for (ProjectMembership pm : memberships) {
                assertThat(pm.getProject()).isNotNull();
                assertThat(pm.getProject().getName()).isNotBlank();
                assertThat(pm.getProject().getManager()).isNotNull();
                assertThat(pm.getProject().getManager().getEmail()).isEqualTo("manager.pm@example.com");
            }
        }
    }

    @Nested
    @DisplayName("Validation Tests")
    class ValidationTests {

        @Test
        @DisplayName("Should reject null project via Bean Validation")
        void shouldRejectNullProject() {
            ProjectMembership membership = new ProjectMembership(null, employee1, ProjectMembershipRole.MEMBER);
            Set<ConstraintViolation<ProjectMembership>> violations = validator.validate(membership);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("project"));
        }

        @Test
        @DisplayName("Should reject null employee via Bean Validation")
        void shouldRejectNullEmployee() {
            ProjectMembership membership = new ProjectMembership(project1, null, ProjectMembershipRole.MEMBER);
            Set<ConstraintViolation<ProjectMembership>> violations = validator.validate(membership);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("employee"));
        }

        @Test
        @DisplayName("Should reject null membershipRole via Bean Validation")
        void shouldRejectNullMembershipRole() {
            ProjectMembership membership = new ProjectMembership(project1, employee1, null);
            Set<ConstraintViolation<ProjectMembership>> violations = validator.validate(membership);

            assertThat(violations).isNotEmpty();
            assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("membershipRole"));
        }
    }

    @Nested
    @DisplayName("Entity Contract Tests")
    class EntityContractTests {

        @Test
        @DisplayName("Should adhere to equals and hashCode contract based on ID")
        void shouldAdhereToEqualsAndHashCode() {
            ProjectMembership m1 = projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee1, ProjectMembershipRole.MEMBER));
            ProjectMembership m2 = projectMembershipRepository.saveAndFlush(new ProjectMembership(project1, employee2, ProjectMembershipRole.LEAD));

            ProjectMembership m1Retrieved = projectMembershipRepository.findById(m1.getId()).orElseThrow();

            assertThat(m1).isEqualTo(m1Retrieved);
            assertThat(m1.hashCode()).isEqualTo(m1Retrieved.hashCode());
            assertThat(m1).isNotEqualTo(m2);
            assertThat(m1).isNotEqualTo(null);
            assertThat(m1).isNotEqualTo(new Object());
        }

        @Test
        @DisplayName("Should produce safe toString without traversing lazy project or employee")
        void shouldProduceSafeToString() {
            ProjectMembership membership = projectMembershipRepository.saveAndFlush(
                    new ProjectMembership(project1, employee1, ProjectMembershipRole.CONTRIBUTOR)
            );
            String str = membership.toString();

            assertThat(str).contains("ProjectMembership");
            assertThat(str).contains("projectId=" + project1.getId());
            assertThat(str).contains("employeeId=" + employee1.getId());
            assertThat(str).contains("membershipRole=CONTRIBUTOR");
            assertThat(str).doesNotContain("password");
        }
    }
}
