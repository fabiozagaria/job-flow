package com.main_project.jobflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;

// Un tipo di risposta per ogni tipo di risultato. oneOf serve a Swagger per mostrarne i campi.
@Schema(oneOf = {PdfJobResultResponse.class, ImageJobResultResponse.class,
        AudioJobResultResponse.class})
public interface JobResultResponse {
}
