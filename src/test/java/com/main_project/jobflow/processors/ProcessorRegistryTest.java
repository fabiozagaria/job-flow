package com.main_project.jobflow.processors;

import com.main_project.jobflow.models.JobInput;
import com.main_project.jobflow.models.inputs.ImageJobInput;
import com.main_project.jobflow.models.inputs.PdfJobInput;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProcessorRegistryTest {

    private final WorkSimulator simulator = new WorkSimulator(Duration.ZERO, 0.0);
    private final PdfJobProcessor pdf = new PdfJobProcessor(simulator);
    private final ImageJobProcessor image = new ImageJobProcessor(simulator);

    @Test
    void resolve_picksTheProcessorOfTheConcreteInput() {
        ProcessorRegistry registry = new ProcessorRegistry(List.of(pdf, image));
        // Dichiarati come JobInput: è quello che vede il worker.
        JobInput pdfInput = new PdfJobInput();
        JobInput imageInput = new ImageJobInput();

        assertThat(registry.resolve(pdfInput)).isSameAs(pdf);
        assertThat(registry.resolve(imageInput)).isSameAs(image);
    }

    @Test
    void resolve_rejectsInputWithoutProcessor() {
        ProcessorRegistry registry = new ProcessorRegistry(List.of(pdf));

        assertThatThrownBy(() -> registry.resolve(new ImageJobInput()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ImageJobInput");
    }

    @Test
    void constructor_rejectsTwoProcessorsForTheSameInput() {
        assertThatThrownBy(() -> new ProcessorRegistry(List.of(pdf, new PdfJobProcessor(simulator))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("PdfJobInput");
    }
}
