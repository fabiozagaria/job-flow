package com.main_project.jobflow.processors;

import com.main_project.jobflow.models.inputs.ImageJobInput;
import com.main_project.jobflow.models.results.ImageJobResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

// Simulazione: non converte nessuna immagine, calcola solo il nome del PNG.
@Component
@RequiredArgsConstructor
public class ImageJobProcessor implements Processor<ImageJobInput, ImageJobResult> {

    static final List<String> FAILURE_REASONS = List.of(
            "Immagine danneggiata",
            "Tempo massimo superato",
            "Spazio insufficiente per il file");

    private final WorkSimulator workSimulator;

    @Override
    public Class<ImageJobInput> inputType() {
        return ImageJobInput.class;
    }

    @Override
    public ImageJobResult process(ImageJobInput input) {
        workSimulator.run(FAILURE_REASONS);

        String fileName = input.getFileName();
        String pngName = fileName.substring(0, fileName.lastIndexOf('.')) + ".png";

        return ImageJobResult.builder()
                .description("%s convertito in %s".formatted(fileName, pngName))
                .build();
    }
}
