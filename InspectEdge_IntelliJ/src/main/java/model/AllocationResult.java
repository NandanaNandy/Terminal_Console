package model;

import java.util.List;

/**
 * Result object returned by the SelectionEngine after attempting to allocate
 * a container to a yard slot.
 *
 * Contains the final coordinate, success flag, and a full constraint audit log
 * to support transparency and decision-support mode.
 */
public class AllocationResult {

    private final boolean success;
    private final String coordinate;        // e.g. "B12-R05-T2"
    private final String failureReason;
    private final List<String> constraintLog;
    private final long decisionLatencyMs;

    // Success constructor
    public AllocationResult(String coordinate, List<String> constraintLog, long latencyMs) {
        this.success = true;
        this.coordinate = coordinate;
        this.failureReason = null;
        this.constraintLog = constraintLog;
        this.decisionLatencyMs = latencyMs;
    }

    // Failure constructor
    public AllocationResult(String failureReason, List<String> constraintLog, long latencyMs, boolean unused) {
        this.success = false;
        this.coordinate = null;
        this.failureReason = failureReason;
        this.constraintLog = constraintLog;
        this.decisionLatencyMs = latencyMs;
    }

    public boolean isSuccess()              { return success; }
    public String getCoordinate()           { return coordinate; }
    public String getFailureReason()        { return failureReason; }
    public List<String> getConstraintLog()  { return constraintLog; }
    public long getDecisionLatencyMs()      { return decisionLatencyMs; }
}
