package com.smartteach.ai.controller;

import com.smartteach.ai.dto.AiQuotaResponse;
import com.smartteach.ai.dto.GenerationResponse;
import com.smartteach.ai.dto.TextGenerationRequest;
import com.smartteach.ai.service.GenerationService;
import com.smartteach.common.exception.ApiException;
import com.smartteach.common.security.CurrentUser;
import com.smartteach.quiz.entity.QuestionKind;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "AI question drafts")
public class GenerationController {

    private static final String EMAIL_CLAIM = "email";

    private final GenerationService generationService;

    @GetMapping("/quota")
    @Operation(summary = "Whether AI drafts are enabled, and how many I used today out of my daily limit")
    public AiQuotaResponse quota(@AuthenticationPrincipal Jwt jwt) {
        return generationService.quota(CurrentUser.id(jwt), jwt.getClaimAsString(EMAIL_CLAIM));
    }

    @PostMapping(path = "/generations", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Draft questions from pasted text (100-30000 characters). Runs in the background: "
            + "follow GET /generations/{id}/events. Nothing is saved to a quiz")
    public GenerationResponse fromText(@AuthenticationPrincipal Jwt jwt,
                                       @Valid @RequestBody TextGenerationRequest request) {
        return generationService.fromText(CurrentUser.id(jwt), jwt.getClaimAsString(EMAIL_CLAIM),
                request.text(), request.count(), request.kinds());
    }

    @PostMapping(path = "/generations", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Draft questions from a PDF (at most 2 MB). kinds: single, multi, true_false, "
            + "short_text, essay; empty means all but essay")
    public GenerationResponse fromPdf(@AuthenticationPrincipal Jwt jwt,
                                      @RequestPart("file") MultipartFile file,
                                      @RequestParam int count,
                                      @RequestParam(required = false) List<String> kinds) throws IOException {
        return generationService.fromPdf(CurrentUser.id(jwt), jwt.getClaimAsString(EMAIL_CLAIM),
                file.getBytes(), count, parseKinds(kinds));
    }

    @GetMapping("/generations/{id}")
    @Operation(summary = "A generation job with its drafts and the questions that were dropped, with reasons")
    public GenerationResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return generationService.get(CurrentUser.id(jwt), id);
    }

    @GetMapping(path = "/generations/{id}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Server-Sent Events: a \"job\" event with the whole job on every change; "
            + "the stream ends when the job is done or failed")
    public SseEmitter events(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return generationService.subscribe(CurrentUser.id(jwt), id);
    }

    private static Set<QuestionKind> parseKinds(List<String> kinds) {
        if (kinds == null) {
            return Set.of();
        }
        try {
            return kinds.stream().map(QuestionKind::fromValue).collect(Collectors.toSet());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest(e.getMessage());
        }
    }
}
