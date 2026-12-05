package com.smartteach.rag.controller;

import com.smartteach.common.ratelimit.RateLimitRule;
import com.smartteach.common.ratelimit.RateLimiter;
import com.smartteach.rag.dto.ChatRequest;
import com.smartteach.rag.dto.ChatResponse;
import com.smartteach.rag.dto.HelpStatusResponse;
import com.smartteach.rag.service.KnowledgeBase;
import com.smartteach.rag.service.KnowledgeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/help")
@RequiredArgsConstructor
@Tag(name = "Help bot", description = "Questions about using SmartTeach, answered from the user guide; no sign-in")
public class HelpController {

    private final KnowledgeService knowledgeService;
    private final RateLimiter rateLimiter;

    @GetMapping("/status")
    @Operation(summary = "Whether the help bot works on this server")
    public HelpStatusResponse status() {
        return new HelpStatusResponse(knowledgeService.enabled());
    }

    @PostMapping("/chat")
    @Operation(summary = "Answer the last message from the user guide, citing pages as [1], [2]...",
            description = "Send the conversation, at most 10 messages, user first, alternating. "
                    + "The server keeps no history. 503 when the bot is off or its AI provider fails.")
    public ChatResponse chat(@Valid @RequestBody ChatRequest request, HttpServletRequest http) {
        rateLimiter.check(RateLimitRule.HELP_CHAT, http.getRemoteAddr());
        return knowledgeService.answer(KnowledgeBase.HELP, null, request.messages());
    }
}
