package com.main_project.jobflow.processors;

import com.main_project.jobflow.models.inputs.PdfJobInput;
import com.main_project.jobflow.models.results.PdfJobResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

// Simulazione: non genera nessun PDF, aspetta e poi riesce o fallisce a caso.
@Component
public class PdfJobProcessor implements Processor<PdfJobInput, PdfJobResult> {

    static final List<String> FAILURE_REASONS = List.of(
            "Font non disponibile",
            "Tempo massimo superato",
            "Spazio insufficiente per il file");

    private final Duration delay;
    private final double failureRate;

    public PdfJobProcessor(@Value("${jobflow.processor.delay}") Duration delay,
                           @Value("${jobflow.processor.failure-rate}") double failureRate) {
        this.delay = delay;
        this.failureRate = failureRate;
    }

    @Override
    public PdfJobResult process(PdfJobInput input) {
        simulateWork();

        // nextDouble() sta in [0, 1): con 0 non fallisce mai, con 1 fallisce sempre.
        if (ThreadLocalRandom.current().nextDouble() < failureRate) {
            int index = ThreadLocalRandom.current().nextInt(FAILURE_REASONS.size());
            throw new JobProcessingException(FAILURE_REASONS.get(index));
        }

        return PdfJobResult.builder()
                .title(input.getTitle())
                .description("PDF \"%s\" generato, titolo di %d caratteri"
                        .formatted(input.getTitle(), input.getTitle().length()))
                .build();
    }

    private void simulateWork() {
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new JobProcessingException("Elaborazione interrotta");
        }
    }
}
