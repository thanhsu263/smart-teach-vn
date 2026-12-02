package com.smartteach.assignment.controller;

import com.smartteach.assignment.dto.AnalyticsResponse;
import com.smartteach.assignment.dto.AssignmentRequest;
import com.smartteach.assignment.dto.AssignmentResponse;
import com.smartteach.assignment.dto.AssignmentSummaryResponse;
import com.smartteach.assignment.dto.AttemptReviewResponse;
import com.smartteach.assignment.dto.QuestionStatsResponse;
import com.smartteach.assignment.dto.ReviewRequest;
import com.smartteach.assignment.service.AnalyticsService;
import com.smartteach.assignment.service.AssignmentDeadlineService;
import com.smartteach.assignment.service.AssignmentService;
import com.smartteach.assignment.service.QuestionStatsService;
import com.smartteach.assignment.service.ResultsExportService;
import com.smartteach.assignment.service.ReviewService;
import com.smartteach.common.dto.PageResponse;
import com.smartteach.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assignments")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Assignments")
public class AssignmentController {

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final AssignmentService assignmentService;
    private final AssignmentDeadlineService deadlineService;
    private final AnalyticsService analyticsService;
    private final QuestionStatsService questionStatsService;
    private final ResultsExportService resultsExportService;
    private final ReviewService reviewService;

    @GetMapping
    @Operation(summary = "List my assignments, newest first, optionally only one class")
    public PageResponse<AssignmentSummaryResponse> list(@AuthenticationPrincipal Jwt jwt,
                                                        @RequestParam(required = false) Long classId,
                                                        @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return assignmentService.list(CurrentUser.id(jwt), classId, pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a draft assignment of a quiz for a class (at most 100 per teacher)")
    public AssignmentResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AssignmentRequest request) {
        return assignmentService.create(CurrentUser.id(jwt), request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an assignment")
    public AssignmentResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return assignmentService.get(CurrentUser.id(jwt), id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit an assignment. After publishing only title, description, dates and reveal policy change")
    public AssignmentResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                     @Valid @RequestBody AssignmentRequest request) {
        return assignmentService.update(CurrentUser.id(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an assignment and all student attempts")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        assignmentService.delete(CurrentUser.id(jwt), id);
    }

    @PostMapping("/{id}/publish")
    @Operation(summary = "Publish a draft: the quiz is copied and students can start with the public code")
    public AssignmentResponse publish(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return assignmentService.publish(CurrentUser.id(jwt), id);
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Close a published assignment: students can no longer answer",
            description = "Attempts still in progress are submitted with the answers saved so far, and the "
                    + "teacher gets a summary email (unless email notifications are off).")
    public AssignmentResponse close(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return deadlineService.close(CurrentUser.id(jwt), id);
    }

    @GetMapping("/{id}/analytics")
    @Operation(summary = "Average score, correct rate per question and progress of every student")
    public AnalyticsResponse analytics(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return analyticsService.analytics(CurrentUser.id(jwt), id);
    }

    @GetMapping("/{id}/attempts/{attemptId}")
    @Operation(summary = "One handed-in attempt with every answer, for grading essays",
            description = "Attached files come with download links valid for 15 minutes.")
    public AttemptReviewResponse review(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                        @PathVariable Long attemptId) {
        return reviewService.review(CurrentUser.id(jwt), id, attemptId);
    }

    @PutMapping("/{id}/attempts/{attemptId}/answers/{position}/review")
    @Operation(summary = "Mark an essay answer right or wrong, with an optional comment",
            description = "When every essay of the attempt is marked, it becomes submitted and gets its score. "
                    + "Marks can be changed later; the score is computed again.")
    public AttemptReviewResponse grade(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                       @PathVariable Long attemptId, @PathVariable int position,
                                       @Valid @RequestBody ReviewRequest request) {
        return reviewService.grade(CurrentUser.id(jwt), id, attemptId, position, request);
    }

    @GetMapping("/{id}/question-stats")
    @Operation(summary = "Item analysis per question: correct rate, discrimination, most chosen wrong answer",
            description = "From submitted attempts. Discrimination = (correct in the best 27% - correct in the "
                    + "worst 27%) / group size; null while fewer than 10 attempts are submitted. "
                    + "tooHard: correct rate below 30%; lowDiscrimination: discrimination below 0.2.")
    public QuestionStatsResponse questionStats(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return questionStatsService.questionStats(CurrentUser.id(jwt), id);
    }

    @GetMapping(path = "/{id}/results.xlsx", produces = XLSX)
    @Operation(summary = "Download the results as Excel: one row per student, plus a statistics sheet")
    public void exportResults(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, HttpServletResponse response)
            throws IOException {
        // Loaded before the first byte is written, so an unknown id still gets a normal 404 body.
        ResultsExportService.Results results = resultsExportService.load(CurrentUser.id(jwt), id);
        response.setContentType(XLSX);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(results.title() + ".xlsx", StandardCharsets.UTF_8).build().toString());
        resultsExportService.write(results, response.getOutputStream());
    }
}
