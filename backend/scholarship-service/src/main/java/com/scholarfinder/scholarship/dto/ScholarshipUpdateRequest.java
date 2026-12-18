package com.scholarfinder.scholarship.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * R3 / ISP-03: the only fields an editor may change on a scholarship, each with its allowed
 * range or format. Fields such as id, institutionId, totalApplications, viewsCount, createdAt
 * and publishedAt are not here, so a request can never set them (mass assignment). This also
 * resolves SonarQube finding java:S4684 on the update endpoint.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScholarshipUpdateRequest {

    private static final String HTTP_URL = "^$|^https?://\\S+$";

    @Size(min = 1, max = 200, message = "Title must be 1 to 200 characters")
    private String title;

    @Size(max = 200, message = "Provider name must be 200 characters or fewer")
    private String providerName;

    @Size(max = 10000, message = "Description must be 10,000 characters or fewer")
    private String description;

    @Pattern(regexp = "^(FULL|PARTIAL|TUITION|LIVING_EXPENSES|MERIT|NEED_BASED|RESEARCH)$",
            message = "Unknown scholarship type")
    private String scholarshipType;

    @Min(value = 0, message = "Coverage must be between 0 and 100")
    @Max(value = 100, message = "Coverage must be between 0 and 100")
    private Integer coveragePercentage;

    @DecimalMin(value = "0", message = "Amount cannot be negative")
    @Digits(integer = 10, fraction = 2, message = "Amount has too many digits")
    private BigDecimal amount;

    @Pattern(regexp = "^$|^[A-Za-z]{3}$", message = "Currency must be a 3-letter code")
    private String currency;

    @Size(max = 50, message = "Too many countries")
    private String[] eligibleCountries;

    @Size(max = 50, message = "Too many fields of study")
    private String[] eligibleFields;

    @Size(max = 10, message = "Too many study levels")
    private String[] eligibleLevels;

    @DecimalMin(value = "0.0", message = "Minimum GPA must be between 0 and 4.0")
    @DecimalMax(value = "4.0", message = "Minimum GPA must be between 0 and 4.0")
    private BigDecimal minGpa;

    @Min(value = 10, message = "Minimum age must be between 10 and 100")
    @Max(value = 100, message = "Minimum age must be between 10 and 100")
    private Integer minAge;

    @Min(value = 10, message = "Maximum age must be between 10 and 100")
    @Max(value = 100, message = "Maximum age must be between 10 and 100")
    private Integer maxAge;

    @Size(max = 20, message = "English test name is too long")
    private String requiredEnglishTest;

    @DecimalMin(value = "0", message = "English score must be between 0 and 120")
    @DecimalMax(value = "120", message = "English score must be between 0 and 120")
    private BigDecimal minEnglishScore;

    @Min(value = 0, message = "A/L passes must be between 0 and 4")
    @Max(value = 4, message = "A/L passes must be between 0 and 4")
    private Integer minAlPasses;

    @Size(max = 30, message = "A/L stream is too long")
    private String requiredAlStream;

    @DecimalMin(value = "-4.0", message = "Z-score must be between -4 and 4")
    @DecimalMax(value = "4.0", message = "Z-score must be between -4 and 4")
    private BigDecimal minZScore;

    private Boolean requiresFinancialNeed;

    @Size(max = 50, message = "Household income value is too long")
    private String maxHouseholdIncome;

    private Boolean sportsAchievementRequired;
    private Boolean leadershipRequired;
    private Boolean firstGenerationPriority;
    private Boolean disabilityFriendly;
    private Boolean returnToHomeRequired;

    private LocalDate applicationDeadline;
    private LocalDate startDate;
    private LocalDate endDate;

    @Min(value = 1, message = "Duration must be between 1 and 120 months")
    @Max(value = 120, message = "Duration must be between 1 and 120 months")
    private Integer durationMonths;

    @Size(max = 30, message = "Too many required documents")
    private String[] requiredDocuments;

    @Size(max = 5000, message = "Additional requirements must be 5,000 characters or fewer")
    private String additionalRequirements;

    @Size(max = 30, message = "Too many benefits")
    private String[] benefits;

    @Size(max = 30, message = "Too many selection criteria")
    private String[] selectionCriteria;

    @Size(max = 30, message = "Too many application steps")
    private String[] applicationSteps;

    @Size(max = 500, message = "Application link is too long")
    @Pattern(regexp = HTTP_URL, message = "Application link must start with http:// or https://")
    private String applicationUrl;

    @Size(max = 255, message = "Contact email is too long")
    @Pattern(regexp = "^$|^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "Contact email is not valid")
    private String contactEmail;

    @Pattern(regexp = "^$|^[0-9+()\\-\\s]{7,20}$", message = "Contact phone is not valid")
    private String contactPhone;

    @Size(max = 500, message = "Website link is too long")
    @Pattern(regexp = HTTP_URL, message = "Website link must start with http:// or https://")
    private String websiteUrl;

    @Size(max = 500, message = "Image link is too long")
    @Pattern(regexp = HTTP_URL, message = "Image link must start with http:// or https://")
    private String imageUrl;

    @Pattern(regexp = "^(DRAFT|ACTIVE|CLOSED|EXPIRED)$", message = "Status must be DRAFT, ACTIVE, CLOSED or EXPIRED")
    private String status;

    private Boolean isFeatured;
}
