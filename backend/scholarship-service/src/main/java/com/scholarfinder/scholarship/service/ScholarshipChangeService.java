package com.scholarfinder.scholarship.service;

import com.scholarfinder.scholarship.entity.Scholarship;
import com.scholarfinder.scholarship.entity.ScholarshipChange;
import com.scholarfinder.scholarship.repository.ScholarshipChangeRepository;
import com.scholarfinder.scholarship.security.AuthUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * R5 / ISP-05: keeps a history of changes to the scholarship fields students rely on.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ScholarshipChangeService {

    private final ScholarshipChangeRepository repository;

    public String snapshot(Scholarship s) {
        if (s == null) {
            return null;
        }
        return "title=" + s.getTitle()
                + "; status=" + s.getStatus()
                + "; deadline=" + s.getApplicationDeadline()
                + "; amount=" + s.getAmount()
                + "; coverage=" + s.getCoveragePercentage()
                + "; minGpa=" + s.getMinGpa()
                + "; minZScore=" + s.getMinZScore()
                + "; minEnglishScore=" + s.getMinEnglishScore()
                + "; ageRange=" + s.getMinAge() + "-" + s.getMaxAge()
                + "; levels=" + (s.getEligibleLevels() == null ? null : Arrays.toString(s.getEligibleLevels()));
    }

    public void recordUpdate(Long scholarshipId, String before, Scholarship after, AuthUser actor) {
        String afterSnapshot = snapshot(after);
        if (Objects.equals(before, afterSnapshot)) {
            return;
        }
        save(scholarshipId, "UPDATE", before, afterSnapshot, actor);
    }

    public void recordDelete(Long scholarshipId, String before, AuthUser actor) {
        save(scholarshipId, "DELETE", before, null, actor);
    }

    public List<ScholarshipChange> history(Long scholarshipId) {
        return repository.findByScholarshipIdOrderByChangedAtDesc(scholarshipId);
    }

    private void save(Long scholarshipId, String action, String before, String after, AuthUser actor) {
        repository.save(ScholarshipChange.builder()
                .scholarshipId(scholarshipId)
                .action(action)
                .changedBy(actor.id())
                .changedByRole(actor.role())
                .oldValues(before)
                .newValues(after)
                .changedAt(LocalDateTime.now())
                .build());
        log.info("SECURITY_AUDIT event=SCHOLARSHIP_{} scholarshipId={} userId={}", action, scholarshipId, actor.id());
    }
}
