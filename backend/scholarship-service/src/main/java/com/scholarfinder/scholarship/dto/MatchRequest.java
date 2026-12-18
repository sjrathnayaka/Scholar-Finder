package com.scholarfinder.scholarship.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request DTO for getting scholarship matches for a student.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchRequest {

    /**
     * The student's user ID.
     */
    @NotNull(message = "studentUserId is required")
    private Long studentUserId;

    /**
     * Optional: Filter by specific scholarship IDs.
     */
    @Size(max = 100, message = "Too many scholarship ids")
    private List<Long> scholarshipIds;

    /**
     * Optional: Filter by education level (UNDERGRADUATE, POSTGRADUATE, PHD).
     */
    @Size(max = 100, message = "Filter value is too long")
    @Pattern(regexp = "^[\\p{L}0-9 ,&()._-]*$", message = "Filter value contains characters that are not allowed")
    private String educationLevel;

    /**
     * Optional: Filter by country.
     */
    @Size(max = 100, message = "Filter value is too long")
    @Pattern(regexp = "^[\\p{L}0-9 ,&()._-]*$", message = "Filter value contains characters that are not allowed")
    private String country;

    /**
     * Optional: Filter by field of study.
     */
    @Size(max = 100, message = "Filter value is too long")
    @Pattern(regexp = "^[\\p{L}0-9 ,&()._-]*$", message = "Filter value contains characters that are not allowed")
    private String fieldOfStudy;

    /**
     * Optional: Filter by scholarship type (FULL, PARTIAL).
     */
    @Size(max = 100, message = "Filter value is too long")
    @Pattern(regexp = "^[\\p{L}0-9 ,&()._-]*$", message = "Filter value contains characters that are not allowed")
    private String scholarshipType;

    /**
     * Minimum match percentage to include (default: 0).
     */
    @Builder.Default
    @Min(value = 0, message = "Minimum match must be between 0 and 100")
    @Max(value = 100, message = "Minimum match must be between 0 and 100")
    private Integer minimumMatchPercentage = 0;

    /**
     * Maximum number of results to return.
     */
    @Builder.Default
    private Integer limit = 50;

    /**
     * Sort order: MATCH_DESC, MATCH_ASC, DEADLINE_ASC, DEADLINE_DESC.
     */
    @Builder.Default
    @Pattern(regexp = "^(MATCH_DESC|MATCH_ASC|DEADLINE_ASC|DEADLINE_DESC)$", message = "Unsupported sort order")
    private String sortBy = "MATCH_DESC";
}
