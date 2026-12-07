package com.taskmatch.task.service;

import com.taskmatch.common.ResourceNotFoundException;
import com.taskmatch.entity.Role;
import com.taskmatch.entity.User;
import com.taskmatch.repository.UserRepository;
import com.taskmatch.task.Task;
import com.taskmatch.task.dto.BurnoutRiskLevel;
import com.taskmatch.task.dto.CapacityHorizonPeriod;
import com.taskmatch.task.dto.EmployeeCapacityHorizonResponse;
import com.taskmatch.task.dto.HorizonPeriodBreakdownDto;
import com.taskmatch.task.dto.TeamHorizonBandwidthDto;
import com.taskmatch.task.dto.WorkforceCapacityForecastSummaryResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class WorkforceCapacityForecastService {

    private final TaskDeliveryRiskService taskDeliveryRiskService;
    private final UserRepository userRepository;

    private final Comparator<EmployeeCapacityHorizonResponse> forecastComparator = Comparator
            .comparing(EmployeeCapacityHorizonResponse::getBurnoutRisk)
            .thenComparing(EmployeeCapacityHorizonResponse::getDailyVelocity, Comparator.reverseOrder())
            .thenComparing(EmployeeCapacityHorizonResponse::getTotalActiveHours, Comparator.reverseOrder())
            .thenComparing(EmployeeCapacityHorizonResponse::getEmployeeId, Comparator.nullsLast(Comparator.naturalOrder()));

    public WorkforceCapacityForecastService(TaskDeliveryRiskService taskDeliveryRiskService,
                                            UserRepository userRepository) {
        this.taskDeliveryRiskService = taskDeliveryRiskService;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<EmployeeCapacityHorizonResponse> getWorkforceForecast(
            Integer capacityThreshold,
            BurnoutRiskLevel burnoutRiskFilter,
            CapacityHorizonPeriod horizonFilter
    ) {
        int threshold = capacityThreshold != null ? capacityThreshold : 40;
        if (threshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }

        TaskDeliveryRiskService.WorkforceRiskEvaluationContext context = taskDeliveryRiskService.buildRiskEvaluationContext(threshold);
        LocalDate today = LocalDate.now();

        // Invert taskAssigneesMap to employeeActiveTasksMap: employeeId -> List<Task>
        Map<Long, List<Task>> employeeActiveTasksMap = buildEmployeeActiveTasksMap(context);

        List<EmployeeCapacityHorizonResponse> forecasts = new ArrayList<>();
        for (User emp : context.allEmployees) {
            List<Task> assignedTasks = employeeActiveTasksMap.getOrDefault(emp.getId(), Collections.emptyList());
            EmployeeCapacityHorizonResponse forecast = buildEmployeeForecast(emp, assignedTasks, threshold, today);

            // Filter by burnout risk
            if (burnoutRiskFilter != null && forecast.getBurnoutRisk() != burnoutRiskFilter) {
                continue;
            }

            // Filter by horizon
            if (horizonFilter != null) {
                HorizonPeriodBreakdownDto horizonBreakdown = forecast.getHorizons().stream()
                        .filter(h -> h.getPeriod() == horizonFilter)
                        .findFirst()
                        .orElse(null);

                if (horizonBreakdown == null || (horizonBreakdown.getAssignedTaskCount() == 0 && !horizonBreakdown.isOverloaded())) {
                    continue;
                }
            }

            forecasts.add(forecast);
        }

        forecasts.sort(forecastComparator);
        return forecasts;
    }

    @Transactional(readOnly = true)
    public WorkforceCapacityForecastSummaryResponse getForecastSummary(Integer capacityThreshold) {
        int threshold = capacityThreshold != null ? capacityThreshold : 40;
        if (threshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }

        TaskDeliveryRiskService.WorkforceRiskEvaluationContext context = taskDeliveryRiskService.buildRiskEvaluationContext(threshold);
        LocalDate today = LocalDate.now();

        Map<Long, List<Task>> employeeActiveTasksMap = buildEmployeeActiveTasksMap(context);

        int totalEmployees = context.allEmployees.size();
        int totalActiveTasks = context.activeTasks.size();
        int totalActiveHours = 0;
        for (Task t : context.activeTasks) {
            totalActiveHours += t.getEstimatedHours() != null ? t.getEstimatedHours() : 0;
        }

        int criticalCrunchCount = 0;
        int elevatedBurnoutCount = 0;
        int balancedCount = 0;
        int underutilizedCount = 0;

        List<EmployeeCapacityHorizonResponse> allForecasts = new ArrayList<>();
        for (User emp : context.allEmployees) {
            List<Task> assignedTasks = employeeActiveTasksMap.getOrDefault(emp.getId(), Collections.emptyList());
            EmployeeCapacityHorizonResponse forecast = buildEmployeeForecast(emp, assignedTasks, threshold, today);
            allForecasts.add(forecast);

            switch (forecast.getBurnoutRisk()) {
                case CRITICAL_CRUNCH -> criticalCrunchCount++;
                case ELEVATED -> elevatedBurnoutCount++;
                case BALANCED -> balancedCount++;
                case UNDERUTILIZED -> underutilizedCount++;
            }
        }

        // Group active tasks by horizon for totalDemandedHours and totalDemandedTaskCount
        Map<CapacityHorizonPeriod, List<Task>> tasksByHorizon = new HashMap<>();
        for (CapacityHorizonPeriod p : CapacityHorizonPeriod.values()) {
            tasksByHorizon.put(p, new ArrayList<>());
        }
        for (Task t : context.activeTasks) {
            CapacityHorizonPeriod p = determineHorizon(t, today);
            tasksByHorizon.get(p).add(t);
        }

        List<TeamHorizonBandwidthDto> horizonBandwidths = new ArrayList<>();
        for (CapacityHorizonPeriod p : CapacityHorizonPeriod.values()) {
            List<Task> horizonTasks = tasksByHorizon.get(p);
            int demandedHours = 0;
            for (Task t : horizonTasks) {
                demandedHours += t.getEstimatedHours() != null ? t.getEstimatedHours() : 0;
            }
            int demandedTaskCount = horizonTasks.size();

            int capacityMultiplier = getCapacityMultiplier(p);
            int totalWorkforceCapacity = totalEmployees * capacityMultiplier * threshold;
            int netBandwidthHours = totalWorkforceCapacity - demandedHours;

            int overloadedCount = 0;
            for (EmployeeCapacityHorizonResponse f : allForecasts) {
                for (HorizonPeriodBreakdownDto h : f.getHorizons()) {
                    if (h.getPeriod() == p && h.isOverloaded()) {
                        overloadedCount++;
                        break;
                    }
                }
            }

            double utilization = 0.0;
            if (totalWorkforceCapacity > 0) {
                double rawUtil = ((double) demandedHours / totalWorkforceCapacity) * 100.0;
                utilization = BigDecimal.valueOf(rawUtil).setScale(2, RoundingMode.HALF_UP).doubleValue();
            }

            horizonBandwidths.add(new TeamHorizonBandwidthDto(
                    p,
                    demandedHours,
                    demandedTaskCount,
                    totalWorkforceCapacity,
                    netBandwidthHours,
                    overloadedCount,
                    utilization
            ));
        }

        return new WorkforceCapacityForecastSummaryResponse(
                totalEmployees,
                totalActiveTasks,
                totalActiveHours,
                criticalCrunchCount,
                elevatedBurnoutCount,
                balancedCount,
                underutilizedCount,
                horizonBandwidths
        );
    }

    @Transactional(readOnly = true)
    public EmployeeCapacityHorizonResponse getEmployeeForecast(Long employeeId, Integer capacityThreshold) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee ID must not be null");
        }
        int threshold = capacityThreshold != null ? capacityThreshold : 40;
        if (threshold < 0) {
            throw new IllegalArgumentException("Capacity threshold must be non-negative");
        }

        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + employeeId));

        if (employee.getRole() != Role.EMPLOYEE) {
            throw new IllegalArgumentException("User must have EMPLOYEE role");
        }

        TaskDeliveryRiskService.WorkforceRiskEvaluationContext context = taskDeliveryRiskService.buildRiskEvaluationContext(threshold);
        LocalDate today = LocalDate.now();

        Map<Long, List<Task>> employeeActiveTasksMap = buildEmployeeActiveTasksMap(context);
        List<Task> assignedTasks = employeeActiveTasksMap.getOrDefault(employeeId, Collections.emptyList());

        return buildEmployeeForecast(employee, assignedTasks, threshold, today);
    }

    public EmployeeCapacityHorizonResponse buildEmployeeForecast(
            User employee,
            List<Task> assignedTasks,
            int capacityThreshold,
            LocalDate today
    ) {
        Map<CapacityHorizonPeriod, List<Task>> horizonTaskMap = new HashMap<>();
        for (CapacityHorizonPeriod p : CapacityHorizonPeriod.values()) {
            horizonTaskMap.put(p, new ArrayList<>());
        }

        int totalActiveHours = 0;
        int totalActiveTasks = assignedTasks.size();
        boolean hasOverdueTasks = false;
        LocalDate latestDueDate = null;

        for (Task task : assignedTasks) {
            int taskHours = task.getEstimatedHours() != null ? task.getEstimatedHours() : 0;
            totalActiveHours += taskHours;

            LocalDate dueDate = task.getDueDate();
            if (dueDate != null) {
                if (dueDate.isBefore(today)) {
                    hasOverdueTasks = true;
                }
                if (latestDueDate == null || dueDate.isAfter(latestDueDate)) {
                    latestDueDate = dueDate;
                }
            }

            CapacityHorizonPeriod horizon = determineHorizon(task, today);
            horizonTaskMap.get(horizon).add(task);
        }

        List<HorizonPeriodBreakdownDto> horizons = new ArrayList<>();
        int immediateAssignedHours = 0;

        for (CapacityHorizonPeriod p : CapacityHorizonPeriod.values()) {
            List<Task> tasksInHorizon = horizonTaskMap.get(p);
            int assignedHours = 0;
            List<Long> taskIds = new ArrayList<>();

            for (Task t : tasksInHorizon) {
                assignedHours += t.getEstimatedHours() != null ? t.getEstimatedHours() : 0;
                taskIds.add(t.getId());
            }
            taskIds.sort(Comparator.naturalOrder());

            if (p == CapacityHorizonPeriod.IMMEDIATE_7D) {
                immediateAssignedHours = assignedHours;
            }

            int capacityLimitHours = getCapacityLimitForHorizon(p, capacityThreshold);
            int remainingCapacityHours = Math.max(0, capacityLimitHours - assignedHours);
            boolean overloaded = assignedHours > capacityLimitHours;

            horizons.add(new HorizonPeriodBreakdownDto(
                    p,
                    assignedHours,
                    tasksInHorizon.size(),
                    capacityLimitHours,
                    remainingCapacityHours,
                    overloaded,
                    taskIds
            ));
        }

        double dailyVelocity = BigDecimal.valueOf((double) immediateAssignedHours / 5.0)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();

        BurnoutRiskLevel burnoutRisk = determineBurnoutRisk(hasOverdueTasks, dailyVelocity);

        LocalDate projectedReleaseDate;
        long daysUntilRelease;
        boolean immediatelyAvailable;

        if (assignedTasks.isEmpty()) {
            projectedReleaseDate = today;
            daysUntilRelease = 0;
            immediatelyAvailable = true;
        } else {
            immediatelyAvailable = false;
            if (latestDueDate != null) {
                projectedReleaseDate = latestDueDate;
                daysUntilRelease = ChronoUnit.DAYS.between(today, latestDueDate);
            } else {
                projectedReleaseDate = null;
                daysUntilRelease = 0;
            }
        }

        return new EmployeeCapacityHorizonResponse(
                employee.getId(),
                employee.getEmail(),
                totalActiveHours,
                totalActiveTasks,
                dailyVelocity,
                burnoutRisk,
                hasOverdueTasks,
                projectedReleaseDate,
                daysUntilRelease,
                immediatelyAvailable,
                horizons
        );
    }

    public CapacityHorizonPeriod determineHorizon(Task task, LocalDate today) {
        LocalDate dueDate = task.getDueDate();
        if (dueDate == null) {
            return CapacityHorizonPeriod.EXTENDED_HORIZON;
        }
        if (dueDate.isBefore(today)) {
            return CapacityHorizonPeriod.IMMEDIATE_7D;
        }

        long days = ChronoUnit.DAYS.between(today, dueDate);
        if (days <= 7) {
            return CapacityHorizonPeriod.IMMEDIATE_7D;
        } else if (days <= 14) {
            return CapacityHorizonPeriod.SHORT_TERM_14D;
        } else if (days <= 30) {
            return CapacityHorizonPeriod.MID_TERM_30D;
        } else {
            return CapacityHorizonPeriod.EXTENDED_HORIZON;
        }
    }

    public BurnoutRiskLevel determineBurnoutRisk(boolean hasOverdueTasks, double dailyVelocity) {
        if (hasOverdueTasks) {
            return BurnoutRiskLevel.CRITICAL_CRUNCH;
        }
        if (dailyVelocity > 8.0) {
            return BurnoutRiskLevel.CRITICAL_CRUNCH;
        }
        if (dailyVelocity > 6.0) {
            return BurnoutRiskLevel.ELEVATED;
        }
        if (dailyVelocity >= 2.0) {
            return BurnoutRiskLevel.BALANCED;
        }
        return BurnoutRiskLevel.UNDERUTILIZED;
    }

    public int getCapacityLimitForHorizon(CapacityHorizonPeriod period, int capacityThreshold) {
        return getCapacityMultiplier(period) * capacityThreshold;
    }

    private int getCapacityMultiplier(CapacityHorizonPeriod period) {
        return switch (period) {
            case IMMEDIATE_7D, SHORT_TERM_14D -> 1;
            case MID_TERM_30D -> 2;
            case EXTENDED_HORIZON -> 4;
        };
    }

    private Map<Long, List<Task>> buildEmployeeActiveTasksMap(TaskDeliveryRiskService.WorkforceRiskEvaluationContext context) {
        Map<Long, List<Task>> map = new HashMap<>();
        for (Task t : context.activeTasks) {
            List<User> assignees = context.taskAssigneesMap.getOrDefault(t.getId(), Collections.emptyList());
            for (User u : assignees) {
                map.computeIfAbsent(u.getId(), k -> new ArrayList<>()).add(t);
            }
        }
        return map;
    }
}
