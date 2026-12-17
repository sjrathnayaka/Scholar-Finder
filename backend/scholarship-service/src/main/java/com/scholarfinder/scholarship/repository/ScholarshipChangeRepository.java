package com.scholarfinder.scholarship.repository;

import com.scholarfinder.scholarship.entity.ScholarshipChange;
import org.springframework.data.repository.Repository;

import java.util.List;

/** Insert-and-read only: no update or delete methods are exposed (R5). */
public interface ScholarshipChangeRepository extends Repository<ScholarshipChange, Long> {

    <S extends ScholarshipChange> S save(S change);

    List<ScholarshipChange> findByScholarshipIdOrderByChangedAtDesc(Long scholarshipId);
}
