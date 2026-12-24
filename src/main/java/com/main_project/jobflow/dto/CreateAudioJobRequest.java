package com.main_project.jobflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateAudioJobRequest(
        @NotBlank
        @Size(max = 25)
        String name,

        // Gli id dei video YouTube hanno 11 caratteri.
        @NotBlank
        @Size(max = 200)
        @Pattern(regexp = "https://((www\\.|m\\.)?youtube\\.com/watch\\?v=|youtu\\.be/)[\\w-]{11}([&?]\\S*)?",
                message = "deve essere il link di un video YouTube")
        String url
) {
}
