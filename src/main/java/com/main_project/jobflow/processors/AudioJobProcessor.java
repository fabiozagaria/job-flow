package com.main_project.jobflow.processors;

import com.main_project.jobflow.models.inputs.AudioJobInput;
import com.main_project.jobflow.models.results.AudioJobResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

// Simulazione: non contatta YouTube e non scarica niente.
@Component
@RequiredArgsConstructor
public class AudioJobProcessor implements Processor<AudioJobInput, AudioJobResult> {

    static final List<String> FAILURE_REASONS = List.of(
            "Video non disponibile",
            "Tempo massimo superato",
            "Spazio insufficiente per il file");

    private final WorkSimulator workSimulator;

    @Override
    public Class<AudioJobInput> inputType() {
        return AudioJobInput.class;
    }

    @Override
    public AudioJobResult process(AudioJobInput input) {
        workSimulator.run(FAILURE_REASONS);

        return AudioJobResult.builder()
                .description("Audio di %s convertito in MP3".formatted(input.getUrl()))
                .build();
    }
}
