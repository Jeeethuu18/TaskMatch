package com.taskmatch.workload;

/**
 * Operational capacity status of an employee based on workload utilization.
 */
public enum CapacityStatus {
    /**
     * Utilization is strictly below 75.0%. The employee has ample capacity for new tasks.
     */
    AVAILABLE,

    /**
     * Utilization is between 75.0% (inclusive) and 100.0% (exclusive).
     * The employee is approaching full capacity.
     */
    NEAR_CAPACITY,

    /**
     * Utilization is exactly 100.0%. The employee is fully booked.
     */
    AT_CAPACITY,

    /**
     * Utilization strictly exceeds 100.0%, or capacity hours are zero/negative.
     * The employee is over-allocated.
     */
    OVER_CAPACITY
}
