package com.kagimbz.common_lib.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Universal API envelope returned by every microservice endpoint.
 *
 * <pre>
 * {
 *   "success": true,
 *   "message": "Loan created successfully",
 *   "data": { ... },           // present on success
 *   "timestamp": "2024-01-01T10:00:00"
 * }
 * </pre>
 *
 * @param <T> the type of the payload wrapped in the response.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private boolean success;
    private String message;
    private T data;

    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();


    /** Wrap a successful payload with a caller-supplied message. */
    public static <T> ApiResponse<T> success(String message, T data) {
        return ApiResponse.<T>builder()
                .success(true)
                .message(message)
                .data(data)
                .build();
    }

    /** Success with no payload (e.g. DELETE operations). */
    public static <T> ApiResponse<T> success(String message) {
        return ApiResponse.<T>builder()
                .success(true)
                .message(message)
                .build();
    }

    /** Wrap a failure reason. Data field is omitted from JSON. */
    public static <T> ApiResponse<T> error(String message) {
        return ApiResponse.<T>builder()
                .success(false)
                .message(message)
                .build();
    }
}
