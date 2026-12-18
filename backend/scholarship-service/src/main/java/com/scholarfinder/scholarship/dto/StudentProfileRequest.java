package com.scholarfinder.scholarship.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request DTO for creating or updating a student profile.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentProfileRequest {

    private Long userId;

    @Size(max = 150, message = "Full name must be 150 characters or fewer")
    private String fullName;
    @Size(max = 255, message = "Email is too long")
    @Pattern(regexp = "^$|^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$", message = "Email is not valid")
    private String email;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @Past(message = "Date of birth must be in the past")
    private LocalDate dateOfBirth;

    @Size(max = 100, message = "Value is too long")
    private String gender;
    @Size(max = 100, message = "Value is too long")
    private String nationality;
    @Pattern(regexp = "^$|^[A-Za-z0-9-]{5,20}$", message = "NIC or passport number is not valid")
    private String nicPassport;
    @Size(max = 100, message = "Value is too long")
    private String district;
    @Size(max = 100, message = "Value is too long")
    private String province;
    @Size(max = 100, message = "Value is too long")
    private String city;
    @Pattern(regexp = "^$|^[0-9+()\\-\\s]{7,20}$", message = "Mobile number is not valid")
    private String mobile;
    @Size(max = 100, message = "Value is too long")
    private String preferredLanguage;

    // Academic Information
    @Size(max = 100, message = "Value is too long")
    private String highestEducation;
    @Size(max = 100, message = "Value is too long")
    private String currentStatus;
    @Size(max = 100, message = "Value is too long")
    private String intendedLevel;
    @Size(max = 100, message = "Value is too long")
    private String intendedYear;
    @Size(max = 100, message = "Value is too long")
    private String preferredMode;
    @Size(max = 100, message = "Value is too long")
    private String preferredLocation;

    // O/L Results
    @Size(max = 100, message = "Value is too long")
    private String olYear;
    @Size(max = 100, message = "Value is too long")
    private String olType;
    @Size(max = 100, message = "Value is too long")
    private String olMedium;
    @Min(value = 0, message = "Must be between 0 and 15")
    @Max(value = 15, message = "Must be between 0 and 15")
    private Integer olPassed;
    @Min(value = 0, message = "Must be between 0 and 15")
    @Max(value = 15, message = "Must be between 0 and 15")
    private Integer olACount;
    @Min(value = 0, message = "Must be between 0 and 15")
    @Max(value = 15, message = "Must be between 0 and 15")
    private Integer olBCount;
    @Min(value = 0, message = "Must be between 0 and 15")
    @Max(value = 15, message = "Must be between 0 and 15")
    private Integer olCCount;
    @Size(max = 100, message = "Value is too long")
    private String mathsGrade;
    @Size(max = 100, message = "Value is too long")
    private String scienceGrade;
    @Size(max = 100, message = "Value is too long")
    private String englishGrade;

    // A/L Results
    @Size(max = 100, message = "Value is too long")
    private String alYear;
    @Size(max = 100, message = "Value is too long")
    private String alStream;
    @Size(max = 100, message = "Value is too long")
    private String alMedium;
    @Size(max = 100, message = "Value is too long")
    private String subject1;
    @Size(max = 100, message = "Value is too long")
    private String grade1;
    @Size(max = 100, message = "Value is too long")
    private String subject2;
    @Size(max = 100, message = "Value is too long")
    private String grade2;
    @Size(max = 100, message = "Value is too long")
    private String subject3;
    @Size(max = 100, message = "Value is too long")
    private String grade3;
    @DecimalMin(value = "-4.0", message = "Z-score must be between -4 and 4")
    @DecimalMax(value = "4.0", message = "Z-score must be between -4 and 4")
    private BigDecimal zScore;

    // English Proficiency
    @Size(max = 100, message = "Value is too long")
    private String englishTest;
    @Size(max = 100, message = "Value is too long")
    private String overallScore;
    @Size(max = 100, message = "Value is too long")
    private String examYear;

    // Financial Information
    @Size(max = 100, message = "Value is too long")
    private String householdIncome;
    @Min(value = 0, message = "Must be between 0 and 30")
    @Max(value = 30, message = "Must be between 0 and 30")
    private Integer dependents;
    @Size(max = 100, message = "Value is too long")
    private String employmentStatus;
    @Size(max = 100, message = "Value is too long")
    private String governmentAssistance;

    // Background Information
    @Size(max = 2000, message = "Value is too long")
    private String background;
    @Size(max = 500, message = "Value is too long")
    private String disability;
    @Size(max = 2000, message = "Value is too long")
    private String sports;
    @Size(max = 2000, message = "Value is too long")
    private String leadership;
    @Size(max = 100, message = "Value is too long")
    private String firstGeneration;

    // Preferences
    @Size(max = 30, message = "Too many countries")
    private String[] preferredCountries;
    @Size(max = 30, message = "Too many fields")
    private String[] preferredFields;
    @Size(max = 100, message = "Value is too long")
    private String scholarshipType;
    @Size(max = 100, message = "Value is too long")
    private String willingToReturn;

    @Size(max = 3000000, message = "Profile picture is too large")
    private String profilePictureUrl;
    @Min(value = 0, message = "Must be between 0 and 100")
    @Max(value = 100, message = "Must be between 0 and 100")
    private Integer profileCompletionPercentage;
}
