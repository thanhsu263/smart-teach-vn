package com.smartteach.quiz.controller;

import com.smartteach.common.dto.PageResponse;
import com.smartteach.common.security.CurrentUser;
import com.smartteach.quiz.dto.BankQuestionResponse;
import com.smartteach.quiz.dto.TagCountResponse;
import com.smartteach.quiz.service.QuestionBankService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/question-bank")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Question bank")
public class QuestionBankController {

    private final QuestionBankService questionBankService;

    @GetMapping
    @Operation(summary = "Search the questions of all my quizzes, best match first, then recently edited quizzes first in question order. "
            + "To reuse one, copy its \"question\" into a quiz and save that quiz")
    public PageResponse<BankQuestionResponse> search(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Words to find, with or without diacritics, each matched as a prefix: "
                    + "\"phuong tri\" finds \"phương trình\". At most 100 characters")
            @RequestParam(required = false) String q,
            @Parameter(description = "single, true_false, multi, short_text or essay")
            @RequestParam(required = false) String kind,
            @Parameter(description = "Exact tag, case-insensitive")
            @RequestParam(required = false) String tag,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return questionBankService.search(CurrentUser.id(jwt), q, kind, tag, pageable);
    }

    @GetMapping("/tags")
    @Operation(summary = "My tags with the number of questions using each, most used first (at most 50)")
    public List<TagCountResponse> tags(@AuthenticationPrincipal Jwt jwt) {
        return questionBankService.tags(CurrentUser.id(jwt));
    }
}
