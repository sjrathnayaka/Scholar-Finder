package com.scholarfinder.scholarship.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Request DTO for submitting a student's scholarship application.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationSubmitRequest {

    private Long studentId;
    private Long scholarshipId;

    @Size(max = 150, message = "Full name must be 150 characters or fewer")
    private String fullName;
    @Size(max = 255, message = "Email is too long")
    @Pattern(regexp = "^$|^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "Email is not valid")
    private String email;
    @Pattern(regexp = "^$|^[0-9+()\\-\\s]{7,20}$", message = "Phone number is not valid")
    private String phone;

    @Size(max = 100, message = "Value is too long")
    private String currentEducation;
    @Size(max = 50, message = "Value is too long")
    private String intendedLevel;
    @Size(max = 100, message = "Value is too long")
    private String fieldOfStudy;
    @Size(max = 50, message = "Value is too long")
    private String alStream;
    @Size(max = 200, message = "A/L results are too long")
    private String alResults;
    @Pattern(regexp = "^$|^-?[0-9]{1,2}(\\.[0-9]{1,5})?$", message = "Z-score must be a number such as 1.2345")
    private String zScore;
    @Pattern(regexp = "^$|^[0-9](\\.[0-9]{1,3})?$", message = "GPA must be a number such as 3.75")
    private String gpa;
    @Size(max = 20, message = "Value is too long")
    private String englishTest;
    @Pattern(regexp = "^$|^[0-9]{1,3}(\\.[0-9]{1,2})?$", message = "English score must be a number")
    private String englishScore;
    @Size(max = 50, message = "Value is too long")
    private String householdIncome;
    @Size(max = 3000, message = "Achievements must be 3,000 characters or fewer")
    private String achievements;

    @Size(max = 3000, message = "Summary must be 3,000 characters or fewer")
    private String qualificationSummary;
    @Size(max = 5000, message = "Cover letter must be 5,000 characters or fewer")
    private String coverLetter;

    @Size(max = 30, message = "Too many required documents")
    private List<String> requiredDocuments;
    @Size(max = 30, message = "Too many documents")
    private List<ApplicationDocumentDto> documents;
}
