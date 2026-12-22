package com.main_project.jobflow.dto;

public record PdfJobResultResponse(
        String title,
        String description
) implements JobResultResponse {
}
