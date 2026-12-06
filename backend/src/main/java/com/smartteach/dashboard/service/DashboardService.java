package com.smartteach.dashboard.service;

import com.smartteach.assignment.service.AnalyticsService;
import com.smartteach.assignment.service.AssignmentService;
import com.smartteach.classroom.service.ClassroomService;
import com.smartteach.dashboard.dto.DashboardSummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Four COUNT queries, each filtered by the teacher, instead of loading every list on the client. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private final ClassroomService classroomService;
    private final AssignmentService assignmentService;
    private final AnalyticsService analyticsService;

    public DashboardSummaryResponse summary(Long ownerId) {
        return new DashboardSummaryResponse(
                classroomService.countClasses(ownerId),
                classroomService.countStudents(ownerId),
                assignmentService.countOpen(ownerId),
                analyticsService.countPendingReview(ownerId));
    }
}
