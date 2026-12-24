package com.main_project.jobflow.worker;

import com.main_project.jobflow.events.JobCreatedEvent;
import com.main_project.jobflow.models.JobInput;
import com.main_project.jobflow.models.JobResult;
import com.main_project.jobflow.processors.JobProcessingException;
import com.main_project.jobflow.processors.ProcessorRegistry;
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
    private final ProcessorRegistry processorRegistry;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleJobCreated(JobCreatedEvent jobCreatedEvent) {
        long jobId = jobCreatedEvent.jobId();
        JobInput input = jobService.markAsProcessing(jobId);
        log.info("Job {} in lavorazione", jobId);

        JobResult result;
        try {
            // Dentro il try: se manca il processor il job deve finire in FAILED, non restare in PROCESSING.
            result = processorRegistry.resolve(input).process(input);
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
