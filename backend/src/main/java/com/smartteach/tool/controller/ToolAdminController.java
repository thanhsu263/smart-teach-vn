package com.smartteach.tool.controller;

import com.smartteach.tool.dto.AdminToolResponse;
import com.smartteach.tool.dto.CreateToolRequest;
import com.smartteach.tool.dto.ReorderToolsRequest;
import com.smartteach.tool.dto.UpdateToolRequest;
import com.smartteach.tool.service.ToolService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/tools")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin", description = "ADMIN role only")
public class ToolAdminController {

    private final ToolService toolService;

    @GetMapping
    @Operation(summary = "All tools, including turned-off ones")
    public List<AdminToolResponse> list() {
        return toolService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a link or embed tool (https only; embeds only from allowed hosts)")
    public AdminToolResponse create(@Valid @RequestBody CreateToolRequest request) {
        return toolService.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Rename, change access, turn on or off")
    public AdminToolResponse update(@PathVariable Long id, @Valid @RequestBody UpdateToolRequest request) {
        return toolService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a link or embed tool; built-in tools can only be turned off")
    public void delete(@PathVariable Long id) {
        toolService.delete(id);
    }

    @PutMapping("/order")
    @Operation(summary = "Save the order of all tools")
    public List<AdminToolResponse> reorder(@Valid @RequestBody ReorderToolsRequest request) {
        return toolService.reorder(request);
    }
}
