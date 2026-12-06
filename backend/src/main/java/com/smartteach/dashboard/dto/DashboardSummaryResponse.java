package com.smartteach.dashboard.dto;

/** The four numbers at the top of the teacher's dashboard. */
public record DashboardSummaryResponse(
        long classCount,
        long studentCount,
        long openAssignmentCount,
        long pendingReviewCount) {
}
