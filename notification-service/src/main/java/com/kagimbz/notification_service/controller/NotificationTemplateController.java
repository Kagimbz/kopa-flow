package com.kagimbz.notification_service.controller;

import com.kagimbz.common_lib.dto.ApiResponse;
import com.kagimbz.notification_service.dto.request.CreateTemplateRequest;
import com.kagimbz.notification_service.dto.response.TemplateResponse;
import com.kagimbz.notification_service.service.NotificationTemplateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for notification template management.
 * Base path: /api/v1/notification-templates
 */
@RestController
@RequestMapping("/api/v1/notification-templates")
@RequiredArgsConstructor
public class NotificationTemplateController {

    private final NotificationTemplateService templateService;

    /**
     * POST /api/v1/notification-templates
     * Create a new template.
     *
     * @param request validated template request
     * @return 201 Created with the persisted template
     */
    @PostMapping
    public ResponseEntity<ApiResponse<TemplateResponse>> createTemplate(@Valid @RequestBody CreateTemplateRequest request) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Template created", templateService.createTemplate(request)));
    }

    /**
     * GET /api/v1/notification-templates
     * Lists all templates.
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<TemplateResponse>>> getAllTemplates() {
        return ResponseEntity.ok(
                ApiResponse.success("Templates retrieved", templateService.getAllTemplates())
        );
    }

    /**
     * GET /api/v1/notification-templates/{id}
     * Retrieves a single template by its id.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TemplateResponse>> getTemplate(@PathVariable Long id) {
        return ResponseEntity.ok(
                ApiResponse.success("Template retrieved", templateService.getTemplateById(id))
        );
    }

    /**
     * PUT /api/v1/notification-templates/{id}
     * Updates the template with the provided id.
     */
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<TemplateResponse>> updateTemplate(
            @PathVariable Long id,
            @Valid @RequestBody CreateTemplateRequest request
    ) {
        return ResponseEntity.ok(
                ApiResponse.success("Template updated", templateService.updateTemplate(id, request))
        );
    }

    /**
     * DELETE /api/v1/notification-templates/{id}
     * Soft-delete: marks the template inactive.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deactivateTemplate(@PathVariable Long id) {
        templateService.deactivateTemplate(id);
        return ResponseEntity.ok(ApiResponse.success("Template deactivated"));
    }
}
