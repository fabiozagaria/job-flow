package com.main_project.jobflow.processors;

import com.main_project.jobflow.models.inputs.PdfJobInput;
import com.main_project.jobflow.models.results.PdfJobResult;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Attesa a zero e probabilità 0 o 1: il caso sparisce e il test dà sempre lo stesso esito.
class PdfJobProcessorTest {

    private final PdfJobInput input = PdfJobInput.builder().title("ciao").textBody("corpo").build();

    @Test
    void process_describesTheGeneratedPdfFromTheInput() {
        PdfJobProcessor processor = new PdfJobProcessor(new WorkSimulator(Duration.ZERO, 0.0));

        PdfJobResult result = processor.process(input);

        assertThat(result.getTitle()).isEqualTo("ciao");
        assertThat(result.getDescription()).isEqualTo("PDF \"ciao\" generato, titolo di 4 caratteri");
    }

    @Test
    void process_failsWithOneOfTheKnownReasons() {
        PdfJobProcessor processor = new PdfJobProcessor(new WorkSimulator(Duration.ZERO, 1.0));

        assertThatThrownBy(() -> processor.process(input))
                .isInstanceOf(JobProcessingException.class)
                .extracting(Throwable::getMessage)
                .isIn(PdfJobProcessor.FAILURE_REASONS);
    }

    @Test
    void process_waitsForTheConfiguredDelay() {
        PdfJobProcessor processor = new PdfJobProcessor(new WorkSimulator(Duration.ofMillis(200), 0.0));
        long start = System.nanoTime();

        processor.process(input);

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(Duration.ofMillis(200));
    }
}
