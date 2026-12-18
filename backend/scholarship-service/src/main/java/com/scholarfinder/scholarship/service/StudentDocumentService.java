package com.scholarfinder.scholarship.service;

import com.scholarfinder.scholarship.dto.StudentDocumentDto;
import com.scholarfinder.scholarship.entity.StudentDocument;
import com.scholarfinder.scholarship.repository.StudentDocumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class StudentDocumentService {

    private static final Pattern DATA_URL_PATTERN =
        Pattern.compile("^data:([^;,]+)?(;base64)?,(.*)$", Pattern.DOTALL);

    // R4 / ISP-04: allowed file types, size and count
    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final int MAX_DOCUMENTS_PER_STUDENT = 10;
    private static final Pattern SAFE_KEY = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    private final StudentDocumentRepository studentDocumentRepository;

    @Transactional(readOnly = true)
    public List<StudentDocumentDto> getDocuments(Long studentId) {
        validateStudentId(studentId);
        return studentDocumentRepository.findByStudentIdOrderByUploadedAtDesc(studentId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    @Transactional
    public StudentDocumentDto upsertDocument(
            Long studentId,
            String documentKey,
            StudentDocumentDto request) {
        validateStudentId(studentId);
        // R4 / ISP-04: restrict document keys to safe characters to prevent path-traversal keys
        String safeKey = requireText(documentKey, "Document id is required");
        if (!SAFE_KEY.matcher(safeKey).matches()) {
            throw new IllegalArgumentException("Document id may only contain letters, numbers, '-' and '_'");
        }

        StudentDocument document = studentDocumentRepository
            .findByStudentIdAndDocumentKey(studentId, safeKey)
            .orElseGet(StudentDocument::new);

        if (document.getId() == null
                && studentDocumentRepository.countByStudentId(studentId) >= MAX_DOCUMENTS_PER_STUDENT) {
            throw new IllegalArgumentException("A student can upload at most " + MAX_DOCUMENTS_PER_STUDENT + " documents");
        }

        byte[] fileData = decodeDataUrl(request.getFileDataUrl());
        if (fileData.length == 0 && document.getFileData() == null && isBlank(request.getFileUrl())) {
            throw new IllegalArgumentException("Document file data is required");
        }
        if (fileData.length > MAX_FILE_BYTES) {
            throw new IllegalArgumentException("Each document must be 5 MB or smaller");
        }
        if (!isBlank(request.getFileUrl()) && !request.getFileUrl().trim().startsWith("https://")) {
            throw new IllegalArgumentException("Document links must use https");
        }

        // R4: the file type is decided from the file's own signature (magic bytes);
        // the name and type sent by the browser are not trusted.
        String detectedType = fileData.length > 0 ? detectFileType(fileData) : document.getFileType();
        if (fileData.length > 0 && detectedType == null) {
            throw new IllegalArgumentException("Only PDF, JPG and PNG files are allowed");
        }
        String fileType = firstNonBlank(detectedType, document.getFileType(), "application/pdf");

        document.setStudentId(studentId);
        document.setDocumentKey(safeKey);
        document.setName(requireText(request.getName(), "Document name is required"));
        document.setStatus(firstNonBlank(request.getStatus(), "uploaded"));
        document.setFileName(sanitizeFileName(firstNonBlank(request.getFileName(), document.getFileName())));
        document.setFileType(fileType);
        document.setFileUrl(emptyToNull(request.getFileUrl()));
        document.setUploadedAt(parseUploadedAt(request.getUploadedAt()));
        if (fileData.length > 0) {
            document.setFileData(fileData);
            document.setFileSize((long) fileData.length);
        } else {
            document.setFileSize(request.getFileSize() != null ? request.getFileSize() : document.getFileSize());
        }

        return toDto(studentDocumentRepository.save(document));
    }

    @Transactional
    public void deleteDocument(Long studentId, String documentKey) {
        validateStudentId(studentId);
        studentDocumentRepository.deleteByStudentIdAndDocumentKey(
            studentId,
            requireText(documentKey, "Document id is required")
        );
    }

    private StudentDocumentDto toDto(StudentDocument document) {
        return StudentDocumentDto.builder()
            .id(document.getDocumentKey())
            .studentId(document.getStudentId())
            .name(document.getName())
            .status(document.getStatus())
            .fileName(document.getFileName())
            .fileType(document.getFileType())
            .fileSize(document.getFileSize())
            .fileDataUrl(toDataUrl(document))
            .fileUrl(document.getFileUrl())
            .uploadedAt(document.getUploadedAt() != null ? document.getUploadedAt().toString() : null)
            .build();
    }

    private String toDataUrl(StudentDocument document) {
        byte[] data = document.getFileData();
        if (data == null || data.length == 0) {
            return null;
        }

        String fileType = firstNonBlank(document.getFileType(), "application/octet-stream");
        return "data:" + fileType + ";base64," + Base64.getEncoder().encodeToString(data);
    }

    private byte[] decodeDataUrl(String fileDataUrl) {
        if (isBlank(fileDataUrl)) {
            return new byte[0];
        }

        Matcher matcher = DATA_URL_PATTERN.matcher(fileDataUrl);
        if (!matcher.matches()) {
            return Base64.getDecoder().decode(fileDataUrl);
        }

        String encodedData = matcher.group(3);
        if (matcher.group(2) != null) {
            return Base64.getDecoder().decode(encodedData);
        }

        return URLDecoder.decode(encodedData, StandardCharsets.UTF_8).getBytes(StandardCharsets.UTF_8);
    }

    /** Returns the MIME type for PDF, PNG or JPEG content, or null for anything else. */
    static String detectFileType(byte[] data) {
        if (data.length >= 4 && data[0] == 0x25 && data[1] == 0x50 && data[2] == 0x44 && data[3] == 0x46) {
            return "application/pdf";
        }
        if (data.length >= 8 && (data[0] & 0xFF) == 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47
                && data[4] == 0x0D && data[5] == 0x0A && data[6] == 0x1A && data[7] == 0x0A) {
            return "image/png";
        }
        if (data.length >= 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        return null;
    }

    /** Removes path characters and control characters from a client-supplied file name. */
    static String sanitizeFileName(String name) {
        if (name == null) {
            return null;
        }
        String base = name.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1);
        base = base.replaceAll("[^A-Za-z0-9._ -]", "_");
        if (base.isBlank() || base.startsWith(".")) {
            base = "document" + base;
        }
        return base.length() > 120 ? base.substring(base.length() - 120) : base;
    }

    private String getMimeTypeFromDataUrl(String fileDataUrl) {
        if (isBlank(fileDataUrl)) {
            return null;
        }

        Matcher matcher = DATA_URL_PATTERN.matcher(fileDataUrl);
        return matcher.matches() ? matcher.group(1) : null;
    }

    private LocalDateTime parseUploadedAt(String value) {
        if (isBlank(value)) {
            return LocalDateTime.now();
        }

        try {
            return OffsetDateTime.parse(value).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            return LocalDateTime.parse(value);
        }
    }

    private void validateStudentId(Long studentId) {
        if (studentId == null || studentId <= 0) {
            throw new IllegalArgumentException("Student id is required");
        }
    }

    private String requireText(String value, String message) {
        if (isBlank(value)) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (!isBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String emptyToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
