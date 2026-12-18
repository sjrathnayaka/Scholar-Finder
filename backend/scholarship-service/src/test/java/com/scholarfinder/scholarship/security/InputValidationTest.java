package com.scholarfinder.scholarship.security;

import com.scholarfinder.scholarship.dto.MatchRequest;
import com.scholarfinder.scholarship.dto.ScholarshipUpdateRequest;
import com.scholarfinder.scholarship.support.TextSanitizer;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * R3 / ISP-03 checks: boundary values, unsupported sort orders, script payloads and unsafe links.
 */
class InputValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private boolean hasViolation(Object request, String field) {
        Set<ConstraintViolation<Object>> violations = validator.validate(request);
        return violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals(field));
    }

    @Test
    void gpaAboveFourIsRejected() {
        ScholarshipUpdateRequest request = ScholarshipUpdateRequest.builder().minGpa(new BigDecimal("4.01")).build();
        assertTrue(hasViolation(request, "minGpa"));
    }

    @Test
    void gpaOfFourIsAccepted() {
        ScholarshipUpdateRequest request = ScholarshipUpdateRequest.builder().minGpa(new BigDecimal("4.0")).build();
        assertFalse(hasViolation(request, "minGpa"));
    }

    @Test
    void zScoreOutsideRangeIsRejected() {
        ScholarshipUpdateRequest request = ScholarshipUpdateRequest.builder().minZScore(new BigDecimal("-4.5")).build();
        assertTrue(hasViolation(request, "minZScore"));
    }

    @Test
    void unknownStatusIsRejected() {
        ScholarshipUpdateRequest request = ScholarshipUpdateRequest.builder().status("PUBLISHED_BY_ME").build();
        assertTrue(hasViolation(request, "status"));
    }

    @Test
    void javascriptLinkIsRejected() {
        ScholarshipUpdateRequest request = ScholarshipUpdateRequest.builder().applicationUrl("javascript:alert(1)").build();
        assertTrue(hasViolation(request, "applicationUrl"));
        assertThrows(IllegalArgumentException.class, () -> TextSanitizer.url("javascript:alert(1)"));
    }

    @Test
    void unsupportedSortOrderIsRejected() {
        MatchRequest request = MatchRequest.builder().studentUserId(1L).sortBy("title; DROP TABLE users").build();
        assertTrue(hasViolation(request, "sortBy"));
    }

    @Test
    void scriptIsRemovedFromStoredText() {
        String cleaned = TextSanitizer.plain("Great scholarship<script>alert('x')</script> for <b>everyone</b>");
        assertEquals("Great scholarship for everyone", cleaned);
    }

    @Test
    void plainTextIsKeptAsItIs() {
        assertEquals("GPA 3.5 < 4.0 & Z-score > 1", TextSanitizer.plain("GPA 3.5 < 4.0 & Z-score > 1"));
        assertEquals("Line one\nLine two", TextSanitizer.plain("Line one\nLine two"));
    }
}
