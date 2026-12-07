package com.taskmatch.recommendation;

import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.job.EmploymentType;
import com.taskmatch.job.Job;
import com.taskmatch.job.JobRepository;
import com.taskmatch.job.JobStatus;
import com.taskmatch.project.Project;
import com.taskmatch.project.ProjectMembership;
import com.taskmatch.project.ProjectMembershipRepository;
import com.taskmatch.project.ProjectMembershipRole;
import com.taskmatch.project.ProjectRepository;
import com.taskmatch.recommendation.intelligence.JobCandidateFeatureExtractionResult;
import com.taskmatch.recommendation.intelligence.JobCandidateFeatureExtractionService;
import com.taskmatch.recommendation.intelligence.JobCandidateFeatureRequirements;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.skill.Skill;
import com.taskmatch.skill.SkillRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskPriority;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.EmployeeTaskMatchResponse;
import com.taskmatch.task.dto.TaskSkillMatchResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.task.service.TaskSkillMatchService;
import com.taskmatch.team.TeamFormationEvaluation;
import com.taskmatch.team.TeamFormationRequest;
import com.taskmatch.team.TeamFormationService;
import com.taskmatch.team.TeamSelectionRequest;
import com.taskmatch.team.TeamSelectionResult;
import com.taskmatch.team.TeamSelectionService;
import com.taskmatch.user.UserProfile;
import com.taskmatch.user.UserProfileRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Stage 12.7.6B regression suite verifying SQL query-count bounds via Hibernate {@link Statistics},
 * elimination of N+1 lazy-loading queries, and scoring/result parity after performance optimizations.
 */
@SpringBootTest
@Transactional
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class RecommendationPerformanceOptimizationIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private UserSkillRepository userSkillRepository;

    @Autowired
    private SkillRepository skillRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMembershipRepository projectMembershipRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TaskSkillRepository taskSkillRepository;

    @Autowired
    private RecommendationProfileService recommendationProfileService;

    @Autowired
    private CandidateJobScoringService candidateJobScoringService;

    @Autowired
    private CandidateJobRecommendationService candidateJobRecommendationService;

    @Autowired
    private CandidateJobRecommendationStrategy candidateJobRecommendationStrategy;

    @Autowired
    private EmployeeTaskRecommendationStrategy employeeTaskRecommendationStrategy;

    @Autowired
    private RecommendationService recommendationService;

    @Autowired
    private RecommendationHistoryRepository recommendationHistoryRepository;

    @Autowired
    private JobCandidateFeatureExtractionService featureExtractionService;

    @Autowired
    private TaskSkillMatchService taskSkillMatchService;

    @Autowired
    private TeamFormationService teamFormationService;

    @Autowired
    private TeamSelectionService teamSelectionService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private List<Skill> skills;
    private User managerA;
    private User managerB;
    private Project projectA;
    private Project projectB;

    @BeforeEach
    void setUp() {
        recommendationHistoryRepository.deleteAll();
        taskSkillRepository.deleteAll();
        taskRepository.deleteAll();
        projectMembershipRepository.deleteAll();
        projectRepository.deleteAll();
        userSkillRepository.deleteAll();
        userProfileRepository.deleteAll();
        jobRepository.deleteAll();
        userRepository.deleteAll();
        skillRepository.deleteAll();

        skills = new ArrayList<>();
        for (String name : List.of("Java", "Spring Boot", "Docker", "PostgreSQL", "Python",
                "C++", "C#", ".NET", "Node.js", "Go", "React", "Kubernetes")) {
            skills.add(skillRepository.saveAndFlush(new Skill(name)));
        }

        managerA = createUser("mgr.a@perf.test", Role.MANAGER);
        managerB = createUser("mgr.b@perf.test", Role.MANAGER);
        projectA = projectRepository.saveAndFlush(new Project("Project Alpha", "Alpha", managerA));
        projectB = projectRepository.saveAndFlush(new Project("Project Beta", "Beta", managerB));
    }

    private User createUser(String email, Role role) {
        return userRepository.saveAndFlush(new User(email, passwordEncoder.encode("Secret123!"), role));
    }

    private void attachProfileAndSkills(User user, int yearsExp, int skillOffset, int skillCount) {
        UserProfile profile = new UserProfile(user);
        profile.updateBasicInfo("First" + user.getId(), "Last" + user.getId(), null, "Remote", "Experienced Java and Docker engineer");
        profile.updateProfessionalInfo(yearsExp, "Engineer", "B.S.");
        userProfileRepository.saveAndFlush(profile);

        for (int i = 0; i < skillCount; i++) {
            Skill skill = skills.get((skillOffset + i) % skills.size());
            userSkillRepository.saveAndFlush(new UserSkill(user, skill, ((int) (user.getId() + i) % 5) + 1));
        }
    }

    private Statistics resetAndClearStats() {
        entityManager.flush();
        entityManager.clear();
        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();
        return stats;
    }

    @Test
    @DisplayName("Group A: getAllCandidateProfiles read queries remain constant (3 SELECTs) as candidate count grows 5 -> 50")
    void recruiterCandidateProfileRetrievalStaysConstantOrder() {
        List<User> seededCandidates = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            User c = createUser("cand5_" + i + "@perf.test", Role.CANDIDATE);
            attachProfileAndSkills(c, 2 + i, i, 3);
            seededCandidates.add(c);
        }

        Statistics stats5 = resetAndClearStats();
        List<RecommendationProfile> profiles5 = recommendationProfileService.getAllCandidateProfiles();
        long queriesFor5 = stats5.getPrepareStatementCount();
        assertThat(profiles5).hasSize(5);
        assertThat(queriesFor5).isEqualTo(3L);

        // Add 45 more candidates (total 50)
        for (int i = 5; i < 50; i++) {
            User c = createUser("cand50_" + i + "@perf.test", Role.CANDIDATE);
            attachProfileAndSkills(c, 1 + (i % 8), i, 4);
            seededCandidates.add(c);
        }

        Statistics stats50 = resetAndClearStats();
        List<RecommendationProfile> profiles50 = recommendationProfileService.getAllCandidateProfiles();
        long queriesFor50 = stats50.getPrepareStatementCount();
        assertThat(profiles50).hasSize(50);
        // Must remain constant (3 queries: users, user_profiles, user_skills JOIN skills), never scaling with N
        assertThat(queriesFor50).isEqualTo(3L);

        // Verify strategy scoring/ordering parity against direct single-profile scoring
        Job job = jobRepository.saveAndFlush(new Job(
                "Backend Engineer",
                "Looking for Java, Spring Boot, and Docker expertise.",
                "Remote",
                EmploymentType.FULL_TIME,
                JobStatus.OPEN
        ));

        RecommendationRequest req = new RecommendationRequest(
                RecommendationTargetType.JOB, job.getId(), RecommendationSubjectType.CANDIDATE, 10
        );
        req.addAttribute("minExperience", 3);

        Statistics strategyStats = resetAndClearStats();
        RecommendationResult strategyResult = candidateJobRecommendationStrategy.recommend(req);
        long readQueries = strategyStats.getPrepareStatementCount();
        // Strategy read queries = 1 (job) + 1 (skills) + 3 (bulk candidate profiles/skills) = 5 SELECTs total, 0 INSERTs
        assertThat(readQueries).isEqualTo(5L);
        assertThat(strategyStats.getEntityInsertCount()).isEqualTo(0L);
        assertThat(strategyResult.getTotalEvaluated()).isEqualTo(50);
        assertThat(strategyResult.getItems()).hasSize(10);

        // Compare top 10 against direct single-profile scoring
        Map<String, CandidateJobScoringService.SkillRequirement> reqSkills =
                candidateJobScoringService.resolveRequiredSkillsFromJobAndCatalog(job, skills);
        for (RecommendationItem item : strategyResult.getItems()) {
            RecommendationProfile singleProfile = recommendationProfileService.getCandidateProfile(item.getSubjectId());
            CandidateJobScoringService.MatchEvaluation directEval =
                    candidateJobScoringService.evaluateMatch(singleProfile, reqSkills, 3);
            assertThat(item.getScore()).isEqualTo(directEval.getScore());
            assertThat(item.getExplanation()).isEqualTo(directEval.getExplanation());
            assertThat(item.getMetadata().get("matchedSkills")).isEqualTo(directEval.getSkillResult().getMatchedSkills());
            assertThat(item.getMetadata().get("missingSkills")).isEqualTo(directEval.getSkillResult().getMissingSkills());
        }

        // Verify history persistence INSERTs separately from strategy read SELECTs
        Statistics fullServiceStats = resetAndClearStats();
        RecommendationResult serviceResult = recommendationService.getRecommendations(req);
        assertThat(serviceResult.getItems()).hasSize(10);
        assertThat(fullServiceStats.getEntityInsertCount()).isEqualTo(10L);
    }

    @Test
    @DisplayName("Group B1/B2: TaskSkillMatchService.findMatchingTasksForEmployee eliminates skill N+1 and consolidates statuses")
    void taskSkillMatchForEmployeeHasZeroSkillNPlusOneAndPreservesManagerIsolation() {
        User employee = createUser("emp.match@perf.test", Role.EMPLOYEE);
        attachProfileAndSkills(employee, 4, 0, 3);

        for (int i = 0; i < 12; i++) {
            Project project = (i % 3 == 0) ? projectA : ((i % 3 == 1) ? projectB : null);
            TaskStatus status = (i % 2 == 0) ? TaskStatus.TODO : TaskStatus.IN_PROGRESS;
            Task t = new Task("Task " + i, "Desc " + i, status, TaskPriority.MEDIUM, 8, LocalDate.now().plusDays(i + 1));
            t.setProject(project);
            t = taskRepository.saveAndFlush(t);

            // Attach distinct uncached skills from across the 12-skill catalog
            taskSkillRepository.saveAndFlush(new TaskSkill(t, skills.get(i % skills.size()), 2));
            taskSkillRepository.saveAndFlush(new TaskSkill(t, skills.get((i + 5) % skills.size()), 3));
        }

        // Global lookup across all 12 tasks and 12 distinct skills:
        // Expect strictly 5 SELECT queries: user, tasks(IN), task_assignments, user_skills, task_skills(JOIN FETCH skill)
        Statistics globalStats = resetAndClearStats();
        List<EmployeeTaskMatchResponse> globalMatches = taskSkillMatchService.findMatchingTasksForEmployee(
                employee.getId(), null, null, null, null, null
        );
        assertThat(globalMatches).hasSize(12);
        assertThat(globalStats.getPrepareStatementCount()).isEqualTo(5L);

        // Manager-scoped lookup: must exclude projectB and standalone (project == null) tasks, still <= 5 SELECTs
        Statistics mgrStats = resetAndClearStats();
        List<EmployeeTaskMatchResponse> mgrMatches = taskSkillMatchService.findMatchingTasksForEmployee(
                employee.getId(), managerA.getId(), null, null, null, null, null
        );
        assertThat(mgrMatches).hasSize(4); // only indices 0, 3, 6, 9 belong to projectA
        assertThat(mgrStats.getPrepareStatementCount()).isEqualTo(5L);
    }

    @Test
    @DisplayName("Group B1/B3: Individual task matching and EmployeeTaskRecommendationStrategy execute 0 lazy Skill SELECTs")
    void individualTaskMatchingHasZeroPerSkillLazyLoads() {
        User emp1 = createUser("emp1.task@perf.test", Role.EMPLOYEE);
        attachProfileAndSkills(emp1, 3, 0, 4);
        User emp2 = createUser("emp2.task@perf.test", Role.EMPLOYEE);
        attachProfileAndSkills(emp2, 5, 2, 4);

        projectMembershipRepository.saveAndFlush(new ProjectMembership(projectA, emp1, ProjectMembershipRole.MEMBER));
        projectMembershipRepository.saveAndFlush(new ProjectMembership(projectA, emp2, ProjectMembershipRole.LEAD));

        Task task = new Task("Multi-skill Task", "Requires 4 skills", TaskStatus.TODO, TaskPriority.HIGH, 10, LocalDate.now().plusDays(3));
        task.setProject(projectA);
        task = taskRepository.saveAndFlush(task);

        for (int i = 0; i < 4; i++) {
            taskSkillRepository.saveAndFlush(new TaskSkill(task, skills.get(i), 2));
        }

        // assessMatch: 1 (task) + 1 (emp) + 1 (task_skills JOIN skill) + 1 (user_skills JOIN skill) = 4 SELECTs (0 lazy skill loads!)
        Statistics assessStats = resetAndClearStats();
        TaskSkillMatchResponse assess = taskSkillMatchService.assessMatch(task.getId(), emp1.getId());
        assertThat(assess.getTotalRequiredSkills()).isEqualTo(4);
        assertThat(assessStats.getPrepareStatementCount()).isEqualTo(4L);

        // findMatchingEmployees: 1 (task) + 1 (task_skills JOIN skill) + 1 (employees) + 1 (user_skills) = 4 SELECTs
        Statistics matchEmpStats = resetAndClearStats();
        List<TaskSkillMatchResponse> empMatches = taskSkillMatchService.findMatchingEmployees(task.getId(), null, null);
        assertThat(empMatches).hasSize(2);
        assertThat(matchEmpStats.getPrepareStatementCount()).isEqualTo(4L);

        // EmployeeTaskRecommendationStrategy: no lazy TaskSkill -> Skill queries
        Statistics strategyStats = resetAndClearStats();
        RecommendationRequest req = new RecommendationRequest(
                RecommendationTargetType.TASK, task.getId(), RecommendationSubjectType.EMPLOYEE, 10
        );
        RecommendationResult res = employeeTaskRecommendationStrategy.recommend(req);
        assertThat(res.getItems()).hasSize(2);
        // task + memberships + task_assignments(byTask) + task_skills(JOIN skill) + user_skills + task_assignments(byEmp) + user_profiles + lazy project = 8
        assertThat(strategyStats.getPrepareStatementCount()).isLessThanOrEqualTo(8L);
    }

    @Test
    @DisplayName("Group B4: KNN feature extraction has 0 conditional N+1 skill queries with explicit keywords and without keywords")
    void knnFeatureExtractionAvoidsConditionalSkillLazyNPlusOne() {
        for (int i = 0; i < 10; i++) {
            User c = createUser("knn" + i + "@perf.test", Role.CANDIDATE);
            attachProfileAndSkills(c, 3, i, 4);
        }
        Job job = jobRepository.saveAndFlush(new Job(
                "Platform Engineer",
                "Java, Docker, Kubernetes microservices role.",
                "Remote",
                EmploymentType.FULL_TIME,
                JobStatus.OPEN
        ));

        // 1. Explicit keywords path: ensureFallbackKnownSkills skips skillRepository.findAll()!
        //    Must STILL do 0 lazy Skill SELECTs (strictly 4 SQL queries: job, users, user_profiles, user_skills JOIN FETCH skill).
        JobCandidateFeatureRequirements explicitKeywordReqs = JobCandidateFeatureRequirements.builder()
                .requiredSkill("Java", 3)
                .keyword("Java")
                .keyword("Docker")
                .build();
        Statistics explicitStats = resetAndClearStats();
        List<JobCandidateFeatureExtractionResult> explicitResults =
                featureExtractionService.extractFeaturesForAllCandidates(job.getId(), explicitKeywordReqs);
        assertThat(explicitResults).hasSize(10);
        assertThat(explicitStats.getPrepareStatementCount()).isEqualTo(4L);

        // 2. Empty requirements path (fallback known skills loaded): strictly 5 SQL queries
        Statistics fallbackStats = resetAndClearStats();
        List<JobCandidateFeatureExtractionResult> fallbackResults =
                featureExtractionService.extractFeaturesForAllCandidates(job.getId(), JobCandidateFeatureRequirements.empty());
        assertThat(fallbackResults).hasSize(10);
        assertThat(fallbackStats.getPrepareStatementCount()).isEqualTo(5L);
    }

    @Test
    @DisplayName("Group C: CandidateJobRecommendationService keeps constant read queries and zero per-job regex recompilation")
    void candidateFacingRecommendationsConstantQueriesAndNoPerJobRegexRecompile() {
        User candidate = createUser("cand.rec@perf.test", Role.CANDIDATE);
        attachProfileAndSkills(candidate, 4, 0, 5);

        for (int i = 0; i < 20; i++) {
            jobRepository.saveAndFlush(new Job(
                    "Engineer " + i,
                    "Looking for Java, C++, .NET, Node.js and Docker experience.",
                    "Remote",
                    EmploymentType.FULL_TIME,
                    JobStatus.OPEN
            ));
        }

        candidateJobScoringService.resetPatternCompileCount();
        Statistics stats = resetAndClearStats();
        CandidateJobRecommendationResult firstRun =
                candidateJobRecommendationService.recommendJobsForCandidate(candidate.getId(), 10);

        assertThat(firstRun.getTotalEvaluated()).isEqualTo(20);
        assertThat(firstRun.getRecommendations()).hasSize(10);
        // 5 service SQL read queries: user, user_profile, user_skills, open_jobs, skills
        assertThat(stats.getPrepareStatementCount()).isEqualTo(5L);
        assertThat(candidateJobScoringService.getPatternCompileCount()).isLessThanOrEqualTo(skills.size());

        // Second run across all 20 jobs must incur 0 new Pattern.compile calls on warm catalog cache
        long compileCountAfterFirst = candidateJobScoringService.getPatternCompileCount();
        CandidateJobRecommendationResult secondRun =
                candidateJobRecommendationService.recommendJobsForCandidate(candidate.getId(), 10);
        assertThat(candidateJobScoringService.getPatternCompileCount()).isEqualTo(compileCountAfterFirst);
        assertThat(secondRun.getRecommendations()).hasSize(10);
        assertThat(secondRun.getRecommendations().get(0).getScore())
                .isEqualTo(firstRun.getRecommendations().get(0).getScore());
    }

    @Test
    @DisplayName("Group E: Team formation and selection use 1 bulk skill lookup and skip redundant user reloads")
    void teamFormationAndSelectionUseBulkSkillLookupAndPreloadedUsers() {
        User emp1 = createUser("tf1@perf.test", Role.EMPLOYEE);
        attachProfileAndSkills(emp1, 5, 0, 6);
        User emp2 = createUser("tf2@perf.test", Role.EMPLOYEE);
        attachProfileAndSkills(emp2, 3, 5, 6);
        projectMembershipRepository.saveAndFlush(new ProjectMembership(projectA, emp1, ProjectMembershipRole.MEMBER));
        projectMembershipRepository.saveAndFlush(new ProjectMembership(projectA, emp2, ProjectMembershipRole.MEMBER));

        Set<Long> skillIds5 = new LinkedHashSet<>();
        for (int i = 0; i < 5; i++) {
            skillIds5.add(skills.get(i).getId());
        }
        Set<Long> skillIds10 = new LinkedHashSet<>();
        for (int i = 0; i < 10; i++) {
            skillIds10.add(skills.get(i).getId());
        }

        // TeamFormationService: 5 vs 10 explicit skills both execute exact constant 6 SELECTs
        // (1 project exists + 1 skills findAllById + 1 memberships JOIN employee + 1 user_profiles + 1 user_skills + 1 task_assignments)
        Statistics tf5Stats = resetAndClearStats();
        TeamFormationEvaluation tf5 = teamFormationService.evaluateTeamFormation(
                new TeamFormationRequest(projectA.getId(), skillIds5, Collections.emptyMap(), 2.0, 2)
        );
        assertThat(tf5.getEligibleCandidateCount()).isEqualTo(2);
        assertThat(tf5Stats.getPrepareStatementCount()).isEqualTo(6L);

        Statistics tf10Stats = resetAndClearStats();
        TeamFormationEvaluation tf10 = teamFormationService.evaluateTeamFormation(
                new TeamFormationRequest(projectA.getId(), skillIds10, Collections.emptyMap(), 2.0, 2)
        );
        assertThat(tf10.getEligibleCandidateCount()).isEqualTo(2);
        assertThat(tf10Stats.getPrepareStatementCount()).isEqualTo(6L);

        // TeamSelectionService: 5 vs 10 explicit skills both execute exact constant 6 SELECTs
        Statistics ts5Stats = resetAndClearStats();
        TeamSelectionResult ts5 = teamSelectionService.selectTeam(
                new TeamSelectionRequest(projectA.getId(), 2, skillIds5, Collections.emptyMap())
        );
        assertThat(ts5.getSelectedTeamSize()).isEqualTo(2);
        assertThat(ts5Stats.getPrepareStatementCount()).isEqualTo(6L);

        Statistics ts10Stats = resetAndClearStats();
        TeamSelectionResult ts10 = teamSelectionService.selectTeam(
                new TeamSelectionRequest(projectA.getId(), 2, skillIds10, Collections.emptyMap())
        );
        assertThat(ts10.getSelectedTeamSize()).isEqualTo(2);
        assertThat(ts10Stats.getPrepareStatementCount()).isEqualTo(6L);
    }
}
