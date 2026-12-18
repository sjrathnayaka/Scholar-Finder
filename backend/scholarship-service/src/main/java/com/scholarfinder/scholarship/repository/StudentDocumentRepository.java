package com.scholarfinder.scholarship.repository;

import com.scholarfinder.scholarship.entity.StudentDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

// R4 / ISP-04: parameterised queries scoped by studentId to keep each student's documents isolated
@Repository
public interface StudentDocumentRepository extends JpaRepository<StudentDocument, Long> {

    List<StudentDocument> findByStudentIdOrderByUploadedAtDesc(Long studentId);

    Optional<StudentDocument> findByStudentIdAndDocumentKey(Long studentId, String documentKey);

    void deleteByStudentIdAndDocumentKey(Long studentId, String documentKey);

    long countByStudentId(Long studentId);
}
