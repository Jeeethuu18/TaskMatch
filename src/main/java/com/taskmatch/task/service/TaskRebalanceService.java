package com.taskmatch.task.service;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.TaskAssignment;
import com.taskmatch.task.TaskAssignmentRepository;
import com.taskmatch.task.TaskRepository;
import com.taskmatch.task.TaskStatus;
import com.taskmatch.task.dto.AssignmentSuitabilityStatus;
import com.taskmatch.task.dto.CurrentAssigneeReliefDto;
import com.taskmatch.task.dto.ReassignmentCandidateDto;
import com.taskmatch.task.dto.RecommendedRecipientDto;
import com.taskmatch.task.dto.TaskOffloadRecommendationDto;
import com.taskmatch.task.dto.TaskReassignmentSuitabilityResponse;
import com.taskmatch.task.dto.WorkloadRebalanceRecommendationResponse;
import com.taskmatch.task.entity.TaskSkill;
import com.taskmatch.task.repository.TaskSkillRepository;
import com.taskmatch.user.UserSkill;
import com.taskmatch.user.UserSkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TaskRebalanceService {

    private final TaskRepository taskRepository;
    private final TaskSkillRepository taskSkillRepository;
    private final UserRepository userRepository;
    private final UserSkillRepository userSkillRepository;
    private final TaskAssignmentRepository taskAssignmentRepository;
    private final TaskSkillMatchService taskSkillMatchService;

    public TaskRebalanceService(TaskRepository taskRepository,
                                TaskSkillRepository taskSkillRepository,
                                UserRepository userRepository,
                                UserSkillRepository userSkillRepository,
                                TaskAssignmentRepository taskAssignmentRepository,
                                TaskSkillMatchService taskSkillMatchService) {
        this.taskRepository = taskRepository;
        this.taskSkillRepository = taskSkillRepository;
        this.userRepository = userRepository;
        this.userSkillRepository = userSkillRepository;
        this.taskAssignmentRepository = taskAssignmentRepository;
        this.taskSkillMatchService = taskSkillMatchService;
    }

    @Transactional(readOnly = true)
    public TaskReassignmentSuitabilityResponse assessTaskReassignment(
            Long taskId,
            int capacityThreshold,
            Boolean availableOnly,
            Boolean fullyQualifiedOnly,
            Double minMatchPercentage
    ) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task ID must not be null");
        }
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        if (minMatchPercentage != null && (minMatchPercentage < 0.0 || minMatchPercentage > 100.0)) {
            throw new IllegalArgumentException("Minimum match percentage must be between 0.0 and 100.0");
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with ID: " + taskId));

        if (task.getStatus() != TaskStatus.TODO && task.getStatus() != TaskStatus.IN_PROGRESS) {
            throw new IllegalArgumentException("Only active tasks (TODO or IN_PROGRESS) are eligible for reassignment advisory");
        }

        int taskEstimatedHours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;

        List<TaskAssignment> currentTaskAssignments = taskAssignmentRepository.findByTaskId(taskId);
        Set<Long> currentAssigneeIds = currentTaskAssignments.stream()
                .map(ta -> ta.getEmployee().getId())
                .collect(Collectors.toSet());

        List<User> allEmployees = userRepository.findByRole(Role.EMPLOYEE);
        if (allEmployees.isEmpty()) {
            return new TaskReassignmentSuitabilityResponse(
                    task.getId(),
                    task.getTitle(),
                    task.getStatus(),
                    task.getPriority(),
                    task.getDueDate(),
                    taskEstimatedHours,
                    Collections.emptyList(),
                    Collections.emptyList()
            );
        }

        List<Long> allEmployeeIds = allEmployees.stream().map(User::getId).toList();

        List<TaskAssignment> allAssignments = taskAssignmentRepository.findByEmployeeIdInWithTask(allEmployeeIds);
        Map<Long, List<TaskAssignment>> assignmentsByEmpId = allAssignments.stream()
                .collect(Collectors.groupingBy(ta -> ta.getEmployee().getId()));

        Map<Long, Integer> empActiveTasks = new HashMap<>();
        Map<Long, Integer> empActiveHours = new HashMap<>();
        for (User emp : allEmployees) {
            List<TaskAssignment> empAs = assignmentsByEmpId.getOrDefault(emp.getId(), Collections.emptyList());
            int aTasks = 0;
            int aHours = 0;
            for (TaskAssignment ta : empAs) {
                Task t = ta.getTask();
                if (t.getStatus() == TaskStatus.TODO || t.getStatus() == TaskStatus.IN_PROGRESS) {
                    aTasks++;
                    aHours += (t.getEstimatedHours() != null ? t.getEstimatedHours() : 0);
                }
            }
            empActiveTasks.put(emp.getId(), aTasks);
            empActiveHours.put(emp.getId(), aHours);
        }

        List<CurrentAssigneeReliefDto> currentAssigneeReliefList = new ArrayList<>();
        for (TaskAssignment ta : currentTaskAssignments) {
            User assignee = ta.getEmployee();
            int activeHours = empActiveHours.getOrDefault(assignee.getId(), 0);
            int hoursAfterRelief = Math.max(0, activeHours - taskEstimatedHours);
            boolean currentlyOverloaded = activeHours > capacityThreshold;
            boolean reliefRelievesOverload = currentlyOverloaded && (hoursAfterRelief <= capacityThreshold);

            currentAssigneeReliefList.add(new CurrentAssigneeReliefDto(
                    assignee.getId(),
                    assignee.getEmail(),
                    activeHours,
                    hoursAfterRelief,
                    currentlyOverloaded,
                    reliefRelievesOverload
            ));
        }
        currentAssigneeReliefList.sort(Comparator.comparing(CurrentAssigneeReliefDto::getEmployeeId));

        List<User> candidateEmployees = allEmployees.stream()
                .filter(emp -> !currentAssigneeIds.contains(emp.getId()))
                .toList();

        List<ReassignmentCandidateDto> candidates = new ArrayList<>();
        if (!candidateEmployees.isEmpty()) {
            List<Long> candidateIds = candidateEmployees.stream().map(User::getId).toList();
            List<TaskSkill> taskSkills = taskSkillRepository.findByTaskId(taskId);
            List<UserSkill> allCandidateSkills = userSkillRepository.findByUserIdIn(candidateIds);
            Map<Long, List<UserSkill>> candidateSkillsByEmpId = allCandidateSkills.stream()
                    .collect(Collectors.groupingBy(us -> us.getUser().getId()));

            for (User candidate : candidateEmployees) {
                List<UserSkill> uSkills = candidateSkillsByEmpId.getOrDefault(candidate.getId(), Collections.emptyList());
                Map<Long, Integer> proficiencies = taskSkillMatchService.buildProficiencyMap(uSkills);
                TaskSkillMatchService.MatchCalculation calc = taskSkillMatchService.calculateMatch(taskSkills, proficiencies);

                int cActiveTasks = empActiveTasks.getOrDefault(candidate.getId(), 0);
                int cActiveHours = empActiveHours.getOrDefault(candidate.getId(), 0);
                int recipientProjectedHours = cActiveHours + taskEstimatedHours;
                boolean projectedOverloaded = recipientProjectedHours > capacityThreshold;
                int remainingCapacityHours = Math.max(0, capacityThreshold - cActiveHours);

                AssignmentSuitabilityStatus status;
                if (calc.fullyQualified && !projectedOverloaded) {
                    status = AssignmentSuitabilityStatus.SUITABLE;
                } else if (calc.fullyQualified && projectedOverloaded) {
                    status = AssignmentSuitabilityStatus.CAPACITY_CONSTRAINED;
                } else if (!calc.fullyQualified && !projectedOverloaded) {
                    status = AssignmentSuitabilityStatus.SKILL_DEFICIENT;
                } else {
                    status = AssignmentSuitabilityStatus.UNSUITABLE;
                }

                if (availableOnly != null && availableOnly && projectedOverloaded) {
                    continue;
                }
                if (fullyQualifiedOnly != null && fullyQualifiedOnly && !calc.fullyQualified) {
                    continue;
                }
                if (minMatchPercentage != null && calc.matchPercentage < minMatchPercentage) {
                    continue;
                }

                candidates.add(new ReassignmentCandidateDto(
                        candidate.getId(),
                        candidate.getEmail(),
                        calc.totalRequired,
                        calc.matchedCount,
                        calc.deficientCount,
                        calc.missingCount,
                        calc.matchPercentage,
                        calc.fullyQualified,
                        calc.breakdowns,
                        cActiveTasks,
                        cActiveHours,
                        recipientProjectedHours,
                        projectedOverloaded,
                        remainingCapacityHours,
                        status
                ));
            }

            Comparator<ReassignmentCandidateDto> comparator = Comparator
                    .comparing(ReassignmentCandidateDto::getSuitabilityStatus)
                    .thenComparing(Comparator.comparing(ReassignmentCandidateDto::getMatchPercentage).reversed())
                    .thenComparing(ReassignmentCandidateDto::getProjectedActiveHours)
                    .thenComparing(ReassignmentCandidateDto::getEmployeeId);

            candidates.sort(comparator);
        }

        return new TaskReassignmentSuitabilityResponse(
                task.getId(),
                task.getTitle(),
                task.getStatus(),
                task.getPriority(),
                task.getDueDate(),
                taskEstimatedHours,
                currentAssigneeReliefList,
                candidates
        );
    }

    @Transactional(readOnly = true)
    public WorkloadRebalanceRecommendationResponse getEmployeeRebalanceRecommendations(
            Long employeeId,
            int capacityThreshold,
            int maxCandidatesPerTask
    ) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        if (maxCandidatesPerTask < 1) {
            throw new IllegalArgumentException("Maximum candidates per task must be at least 1");
        }

        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }

        List<TaskAssignment> empAssignments = taskAssignmentRepository.findByEmployeeIdInWithTask(Collections.singleton(employeeId));
        List<Task> activeTasks = new ArrayList<>();
        int currentActiveHours = 0;
        for (TaskAssignment ta : empAssignments) {
            Task t = ta.getTask();
            if (t.getStatus() == TaskStatus.TODO || t.getStatus() == TaskStatus.IN_PROGRESS) {
                activeTasks.add(t);
                currentActiveHours += (t.getEstimatedHours() != null ? t.getEstimatedHours() : 0);
            }
        }

        int currentActiveTasks = activeTasks.size();
        boolean isOverloaded = currentActiveHours > capacityThreshold;
        int overloadHours = Math.max(0, currentActiveHours - capacityThreshold);

        if (!isOverloaded) {
            return new WorkloadRebalanceRecommendationResponse(
                    employee.getId(),
                    employee.getEmail(),
                    capacityThreshold,
                    currentActiveTasks,
                    currentActiveHours,
                    false,
                    0,
                    Collections.emptyList()
            );
        }

        List<User> allEmployees = userRepository.findByRole(Role.EMPLOYEE);
        List<Long> allEmpIds = allEmployees.stream().map(User::getId).toList();

        List<TaskAssignment> allAssignments = taskAssignmentRepository.findByEmployeeIdInWithTask(allEmpIds);
        Map<Long, Integer> empActiveHours = new HashMap<>();
        for (TaskAssignment ta : allAssignments) {
            Task t = ta.getTask();
            if (t.getStatus() == TaskStatus.TODO || t.getStatus() == TaskStatus.IN_PROGRESS) {
                empActiveHours.merge(ta.getEmployee().getId(), t.getEstimatedHours() != null ? t.getEstimatedHours() : 0, Integer::sum);
            }
        }

        List<Long> activeTaskIds = activeTasks.stream().map(Task::getId).toList();
        List<TaskSkill> allTaskSkills = taskSkillRepository.findByTaskIdIn(activeTaskIds);
        Map<Long, List<TaskSkill>> taskSkillsByTaskId = allTaskSkills.stream()
                .collect(Collectors.groupingBy(ts -> ts.getTask().getId()));

        List<TaskAssignment> activeTaskAssignments = taskAssignmentRepository.findByTaskIdIn(activeTaskIds);
        Map<Long, Set<Long>> assigneesByTaskId = activeTaskAssignments.stream()
                .collect(Collectors.groupingBy(
                        ta -> ta.getTask().getId(),
                        Collectors.mapping(ta -> ta.getEmployee().getId(), Collectors.toSet())
                ));

        List<UserSkill> allUserSkills = userSkillRepository.findByUserIdIn(allEmpIds);
        Map<Long, List<UserSkill>> skillsByEmpId = allUserSkills.stream()
                .collect(Collectors.groupingBy(us -> us.getUser().getId()));

        Map<Long, Map<Long, Integer>> proficienciesByEmpId = new HashMap<>();
        for (User emp : allEmployees) {
            proficienciesByEmpId.put(emp.getId(), taskSkillMatchService.buildProficiencyMap(skillsByEmpId.getOrDefault(emp.getId(), Collections.emptyList())));
        }

        return buildEmployeeRebalanceRecommendation(
                employee,
                capacityThreshold,
                maxCandidatesPerTask,
                activeTasks,
                currentActiveHours,
                allEmployees,
                empActiveHours,
                taskSkillsByTaskId,
                assigneesByTaskId,
                proficienciesByEmpId
        );
    }

    @Transactional(readOnly = true)
    public List<WorkloadRebalanceRecommendationResponse> getTeamOverloadRebalanceSummary(
            int capacityThreshold,
            int maxCandidatesPerTask
    ) {
        if (capacityThreshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }
        if (maxCandidatesPerTask < 1) {
            throw new IllegalArgumentException("Maximum candidates per task must be at least 1");
        }

        List<User> allEmployees = userRepository.findByRole(Role.EMPLOYEE);
        if (allEmployees.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> allEmpIds = allEmployees.stream().map(User::getId).toList();

        List<TaskAssignment> allAssignments = taskAssignmentRepository.findByEmployeeIdInWithTask(allEmpIds);
        Map<Long, List<Task>> empActiveTasksMap = new HashMap<>();
        Map<Long, Integer> empActiveHoursMap = new HashMap<>();

        for (TaskAssignment ta : allAssignments) {
            Task t = ta.getTask();
            if (t.getStatus() == TaskStatus.TODO || t.getStatus() == TaskStatus.IN_PROGRESS) {
                empActiveTasksMap.computeIfAbsent(ta.getEmployee().getId(), k -> new ArrayList<>()).add(t);
                empActiveHoursMap.merge(ta.getEmployee().getId(), t.getEstimatedHours() != null ? t.getEstimatedHours() : 0, Integer::sum);
            }
        }

        List<User> overloadedEmployees = allEmployees.stream()
                .filter(e -> empActiveHoursMap.getOrDefault(e.getId(), 0) > capacityThreshold)
                .toList();

        if (overloadedEmployees.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> allActiveTaskIds = new HashSet<>();
        for (User emp : overloadedEmployees) {
            List<Task> tasks = empActiveTasksMap.getOrDefault(emp.getId(), Collections.emptyList());
            for (Task t : tasks) {
                allActiveTaskIds.add(t.getId());
            }
        }

        Map<Long, List<TaskSkill>> taskSkillsByTaskId = Collections.emptyMap();
        Map<Long, Set<Long>> assigneesByTaskId = Collections.emptyMap();
        if (!allActiveTaskIds.isEmpty()) {
            List<TaskSkill> allTaskSkills = taskSkillRepository.findByTaskIdIn(allActiveTaskIds);
            taskSkillsByTaskId = allTaskSkills.stream()
                    .collect(Collectors.groupingBy(ts -> ts.getTask().getId()));

            List<TaskAssignment> activeTaskAssignments = taskAssignmentRepository.findByTaskIdIn(allActiveTaskIds);
            assigneesByTaskId = activeTaskAssignments.stream()
                    .collect(Collectors.groupingBy(
                            ta -> ta.getTask().getId(),
                            Collectors.mapping(ta -> ta.getEmployee().getId(), Collectors.toSet())
                    ));
        }

        List<UserSkill> allUserSkills = userSkillRepository.findByUserIdIn(allEmpIds);
        Map<Long, List<UserSkill>> skillsByEmpId = allUserSkills.stream()
                .collect(Collectors.groupingBy(us -> us.getUser().getId()));

        Map<Long, Map<Long, Integer>> proficienciesByEmpId = new HashMap<>();
        for (User emp : allEmployees) {
            proficienciesByEmpId.put(emp.getId(), taskSkillMatchService.buildProficiencyMap(skillsByEmpId.getOrDefault(emp.getId(), Collections.emptyList())));
        }

        List<WorkloadRebalanceRecommendationResponse> responses = new ArrayList<>();
        for (User employee : overloadedEmployees) {
            List<Task> activeTasks = empActiveTasksMap.getOrDefault(employee.getId(), Collections.emptyList());
            int currentActiveHours = empActiveHoursMap.getOrDefault(employee.getId(), 0);

            WorkloadRebalanceRecommendationResponse response = buildEmployeeRebalanceRecommendation(
                    employee,
                    capacityThreshold,
                    maxCandidatesPerTask,
                    activeTasks,
                    currentActiveHours,
                    allEmployees,
                    empActiveHoursMap,
                    taskSkillsByTaskId,
                    assigneesByTaskId,
                    proficienciesByEmpId
            );
            responses.add(response);
        }

        Comparator<WorkloadRebalanceRecommendationResponse> teamComparator = Comparator
                .comparing(WorkloadRebalanceRecommendationResponse::getOverloadHours, Comparator.reverseOrder())
                .thenComparing(WorkloadRebalanceRecommendationResponse::getCurrentActiveHours, Comparator.reverseOrder())
                .thenComparing(WorkloadRebalanceRecommendationResponse::getEmployeeId);

        responses.sort(teamComparator);
        return responses;
    }

    private WorkloadRebalanceRecommendationResponse buildEmployeeRebalanceRecommendation(
            User employee,
            int capacityThreshold,
            int maxCandidatesPerTask,
            List<Task> employeeActiveTasks,
            int currentActiveHours,
            List<User> allEmployees,
            Map<Long, Integer> empActiveHours,
            Map<Long, List<TaskSkill>> taskSkillsByTaskId,
            Map<Long, Set<Long>> assigneesByTaskId,
            Map<Long, Map<Long, Integer>> proficienciesByEmpId
    ) {
        int currentActiveTasks = employeeActiveTasks.size();
        boolean isOverloaded = currentActiveHours > capacityThreshold;
        int overloadHours = Math.max(0, currentActiveHours - capacityThreshold);

        if (!isOverloaded) {
            return new WorkloadRebalanceRecommendationResponse(
                    employee.getId(),
                    employee.getEmail(),
                    capacityThreshold,
                    currentActiveTasks,
                    currentActiveHours,
                    false,
                    0,
                    Collections.emptyList()
            );
        }

        List<TaskOffloadRecommendationDto> offloadRecommendations = new ArrayList<>();

        for (Task task : employeeActiveTasks) {
            int taskEstHours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;
            int sourceHoursAfterOffload = Math.max(0, currentActiveHours - taskEstHours);
            boolean offloadRelievesOverload = (sourceHoursAfterOffload <= capacityThreshold);

            Set<Long> currentTaskAssigneeIds = assigneesByTaskId.getOrDefault(task.getId(), Collections.emptySet());
            List<TaskSkill> taskSkills = taskSkillsByTaskId.getOrDefault(task.getId(), Collections.emptyList());

            List<RecommendedRecipientCandidate> taskCandidates = new ArrayList<>();
            for (User cand : allEmployees) {
                if (currentTaskAssigneeIds.contains(cand.getId())) {
                    continue;
                }

                Map<Long, Integer> proficiencies = proficienciesByEmpId.getOrDefault(cand.getId(), Collections.emptyMap());
                TaskSkillMatchService.MatchCalculation calc = taskSkillMatchService.calculateMatch(taskSkills, proficiencies);

                int candCurrentHours = empActiveHours.getOrDefault(cand.getId(), 0);
                int recipientProjectedHours = candCurrentHours + taskEstHours;
                boolean recipientProjectedOverloaded = recipientProjectedHours > capacityThreshold;

                AssignmentSuitabilityStatus status;
                if (calc.fullyQualified && !recipientProjectedOverloaded) {
                    status = AssignmentSuitabilityStatus.SUITABLE;
                } else if (calc.fullyQualified && recipientProjectedOverloaded) {
                    status = AssignmentSuitabilityStatus.CAPACITY_CONSTRAINED;
                } else if (!calc.fullyQualified && !recipientProjectedOverloaded) {
                    status = AssignmentSuitabilityStatus.SKILL_DEFICIENT;
                } else {
                    status = AssignmentSuitabilityStatus.UNSUITABLE;
                }

                taskCandidates.add(new RecommendedRecipientCandidate(
                        cand.getId(),
                        cand.getEmail(),
                        calc.matchPercentage,
                        status,
                        candCurrentHours,
                        recipientProjectedHours
                ));
            }

            int viableCandidateCount = (int) taskCandidates.stream()
                    .filter(c -> c.status == AssignmentSuitabilityStatus.SUITABLE)
                    .count();

            Comparator<RecommendedRecipientCandidate> candidateComparator = Comparator
                    .comparing((RecommendedRecipientCandidate c) -> c.status)
                    .thenComparing(Comparator.comparing((RecommendedRecipientCandidate c) -> c.matchPercentage).reversed())
                    .thenComparing(c -> c.recipientProjectedHours)
                    .thenComparing(c -> c.employeeId);

            taskCandidates.sort(candidateComparator);

            List<RecommendedRecipientDto> topRecipients = taskCandidates.stream()
                    .limit(maxCandidatesPerTask)
                    .map(c -> new RecommendedRecipientDto(
                            c.employeeId,
                            c.email,
                            c.matchPercentage,
                            c.status,
                            c.recipientCurrentHours,
                            c.recipientProjectedHours
                    ))
                    .toList();

            offloadRecommendations.add(new TaskOffloadRecommendationDto(
                    task.getId(),
                    task.getTitle(),
                    task.getStatus(),
                    task.getPriority(),
                    task.getDueDate(),
                    taskEstHours,
                    sourceHoursAfterOffload,
                    offloadRelievesOverload,
                    viableCandidateCount,
                    topRecipients
            ));
        }

        Comparator<TaskOffloadRecommendationDto> offloadComparator = Comparator
                .comparing(TaskOffloadRecommendationDto::getViableCandidateCount, Comparator.reverseOrder())
                .thenComparing(TaskOffloadRecommendationDto::isOffloadRelievesOverload, Comparator.reverseOrder())
                .thenComparing((TaskOffloadRecommendationDto dto) -> dto.getTaskPriority() != null ? dto.getTaskPriority().ordinal() : -1, Comparator.reverseOrder())
                .thenComparing(TaskOffloadRecommendationDto::getTaskDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(TaskOffloadRecommendationDto::getTaskId);

        offloadRecommendations.sort(offloadComparator);

        return new WorkloadRebalanceRecommendationResponse(
                employee.getId(),
                employee.getEmail(),
                capacityThreshold,
                currentActiveTasks,
                currentActiveHours,
                true,
                overloadHours,
                offloadRecommendations
        );
    }

    private static class RecommendedRecipientCandidate {
        final Long employeeId;
        final String email;
        final double matchPercentage;
        final AssignmentSuitabilityStatus status;
        final int recipientCurrentHours;
        final int recipientProjectedHours;

        RecommendedRecipientCandidate(Long employeeId,
                                      String email,
                                      double matchPercentage,
                                      AssignmentSuitabilityStatus status,
                                      int recipientCurrentHours,
                                      int recipientProjectedHours) {
            this.employeeId = employeeId;
            this.email = email;
            this.matchPercentage = matchPercentage;
            this.status = status;
            this.recipientCurrentHours = recipientCurrentHours;
            this.recipientProjectedHours = recipientProjectedHours;
        }
    }
}
