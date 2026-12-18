package com.scholarfinder.scholarship.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StudentDocumentDto {

    @Size(max = 64, message = "id is too long")
    private String id;
    private Long studentId;
    @Size(max = 150, message = "name is too long")
    private String name;
    @Size(max = 30, message = "status is too long")
    private String status;
    @Size(max = 255, message = "fileName is too long")
    private String fileName;
    @Size(max = 100, message = "fileType is too long")
    private String fileType;
    private Long fileSize;
    private String fileDataUrl;
    @Size(max = 500, message = "fileUrl is too long")
    private String fileUrl;
    @Size(max = 40, message = "uploadedAt is too long")
    private String uploadedAt;
}
