package com.taskmatch.workload;

/**
 * Categorization of employee availability derived from workload and capacity utilization.
 */
public enum AvailabilityStatus {

    /**
     * Employee has substantial available capacity (utilization &lt; 75%).
     */
    AVAILABLE,

    /**
     * Employee has limited available capacity (75% &le; utilization &lt; 100%).
     */
    LIMITED,

    /**
     * Employee has reached maximum capacity with zero available capacity (utilization == 100%).
     */
    UNAVAILABLE,

    /**
     * Employee workload exceeds capacity or capacity is zero/negative (utilization &gt; 100% or capacity &le; 0).
     */
    OVER_CAPACITY
}
