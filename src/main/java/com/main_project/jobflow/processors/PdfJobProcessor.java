package com.main_project.jobflow.processors;

import com.main_project.jobflow.models.inputs.PdfJobInput;
import com.main_project.jobflow.models.results.PdfJobResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

// Simulazione: non genera nessun PDF.
@Component
@RequiredArgsConstructor
public class PdfJobProcessor implements Processor<PdfJobInput, PdfJobResult> {

    static final List<String> FAILURE_REASONS = List.of(
            "Font non disponibile",
            "Tempo massimo superato",
            "Spazio insufficiente per il file");

    private final WorkSimulator workSimulator;

    @Override
    public Class<PdfJobInput> inputType() {
        return PdfJobInput.class;
    }

    @Override
    public PdfJobResult process(PdfJobInput input) {
        workSimulator.run(FAILURE_REASONS);

        return PdfJobResult.builder()
                .title(input.getTitle())
                .description("PDF \"%s\" generato, titolo di %d caratteri"
                        .formatted(input.getTitle(), input.getTitle().length()))
                .build();
    }
}
