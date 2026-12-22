package com.main_project.jobflow.worker;

import com.main_project.jobflow.events.JobCreatedEvent;
import com.main_project.jobflow.models.inputs.PdfJobInput;
import com.main_project.jobflow.models.results.PdfJobResult;
import com.main_project.jobflow.processors.JobProcessingException;
import com.main_project.jobflow.processors.Processor;
import com.main_project.jobflow.services.JobService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class JobWorker {
    private final JobService jobService;
    private final Processor<PdfJobInput, PdfJobResult> processor;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleJobCreated(JobCreatedEvent jobCreatedEvent) {
        long jobId = jobCreatedEvent.jobId();
        // Cast provvisorio: c'è un solo tipo di lavoro. Lo sostituirà il ProcessorRegistry.
        PdfJobInput input = (PdfJobInput) jobService.markAsProcessing(jobId);
        log.info("Job {} in lavorazione", jobId);

        PdfJobResult result;
        try {
            result = processor.process(input);
        } catch (JobProcessingException e) {
            jobService.markAsFailed(jobId, e.getMessage());
            log.info("Job {} fallito: {}", jobId, e.getMessage());
            return;
        } catch (RuntimeException e) {
            log.error("Errore imprevisto nel job {}", jobId, e);
            jobService.markAsFailed(jobId, "Errore imprevisto durante l'elaborazione");
            return;
        }

        jobService.markAsCompleted(jobId, result);
        log.info("Job {} completato", jobId);
    }
}
