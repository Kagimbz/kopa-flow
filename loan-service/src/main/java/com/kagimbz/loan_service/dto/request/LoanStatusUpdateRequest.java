package com.kagimbz.loan_service.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Payload for creating a loan status update request.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoanStatusUpdateRequest {
    @NotBlank
    private String reason;
}
