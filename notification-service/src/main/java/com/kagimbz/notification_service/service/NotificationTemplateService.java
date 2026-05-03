package com.kagimbz.notification_service.service;

import com.kagimbz.common_lib.exception.BusinessException;
import com.kagimbz.common_lib.exception.ResourceNotFoundException;
import com.kagimbz.notification_service.dto.request.CreateTemplateRequest;
import com.kagimbz.notification_service.dto.response.TemplateResponse;
import com.kagimbz.notification_service.model.NotificationTemplate;
import com.kagimbz.notification_service.repository.NotificationTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * CRUD service for {@link NotificationTemplate} management.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationTemplateService {

    private final NotificationTemplateRepository templateRepository;

    // Create

    /**
     * Registers a new template.
     * Validates that the eventType, channel and active combo is unique before persisting.
     */
    @Transactional
    public TemplateResponse createTemplate(CreateTemplateRequest request) {
        // Enforce one active template per (eventType, channel) pair
        templateRepository.findByEventTypeAndChannelAndActiveTrue(request.getEventType(), request.getChannel())
                .ifPresent(t -> {
                    throw new BusinessException(
                            "An active template already exists for eventType=" + request.getEventType()
                                    + " and channel=" + request.getChannel()
                                    + ". Deactivate it before creating a new one.");
                });

        NotificationTemplate template = NotificationTemplate.builder()
                .eventType(request.getEventType())
                .channel(request.getChannel())
                .subject(request.getSubject())
                .body(request.getBody())
                .active(true)
                .build();

        return mapToResponse(templateRepository.save(template));
    }

    // Read

    @Transactional(readOnly = true)
    public List<TemplateResponse> getAllTemplates() {
        return templateRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public TemplateResponse getTemplateById(Long id) {
        return mapToResponse(findOrThrow(id));
    }

    // Update

    /** Template update */
    @Transactional
    public TemplateResponse updateTemplate(Long id, CreateTemplateRequest request) {
        NotificationTemplate template = findOrThrow(id);

        // eventType and channel are immutable after creation
        template.setSubject(request.getSubject());
        template.setBody(request.getBody());

        return mapToResponse(templateRepository.save(template));
    }

    // Deactivate

    /** Soft-delete. */
    @Transactional
    public void deactivateTemplate(Long id) {
        NotificationTemplate template = findOrThrow(id);
        template.setActive(false);
        templateRepository.save(template);
    }

    // Helper methods

    private NotificationTemplate findOrThrow(Long id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationTemplate", id));
    }

    private TemplateResponse mapToResponse(NotificationTemplate t) {
        return TemplateResponse.builder()
                .id(t.getId())
                .eventType(t.getEventType())
                .channel(t.getChannel())
                .subject(t.getSubject())
                .body(t.getBody())
                .active(t.getActive())
                .createdAt(t.getCreatedAt())
                .updatedAt(t.getUpdatedAt())
                .build();
    }
}
