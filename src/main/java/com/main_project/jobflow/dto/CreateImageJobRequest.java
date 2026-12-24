package com.main_project.jobflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateImageJobRequest(
        @NotBlank
        @Size(max = 25)
        String name,

        @NotBlank
        @Size(max = 100)
        @Pattern(regexp = "(?i).+\\.jpe?g", message = "deve essere un file .jpg o .jpeg")
        String fileName
) {
}
