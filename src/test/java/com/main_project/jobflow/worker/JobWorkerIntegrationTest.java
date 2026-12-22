package com.main_project.jobflow.worker;

import com.main_project.jobflow.dto.CreatePdfJobRequest;
import com.main_project.jobflow.models.Job;
import com.main_project.jobflow.models.StatusJob;
import com.main_project.jobflow.models.results.PdfJobResult;
import com.main_project.jobflow.processors.JobProcessingException;
import com.main_project.jobflow.processors.PdfJobProcessor;
import com.main_project.jobflow.services.JobService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Tutto il giro vero: createPdfJob -> commit -> evento -> worker -> database. Serve PostgreSQL.
// Niente @Transactional sul test: senza un commit vero l'evento AFTER_COMMIT non partirebbe.
// Per questo i job creati vanno cancellati a mano.
@SpringBootTest
class JobWorkerIntegrationTest {

    @Autowired
    private JobService jobService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private PdfJobProcessor processor;

    private final List<Long> createdJobs = new ArrayList<>();

    @AfterEach
    void deleteCreatedJobs() {
        transactionTemplate.executeWithoutResult(tx -> createdJobs.forEach(id -> {
            Job job = entityManager.find(Job.class, id);
            entityManager.remove(job);
            entityManager.remove(job.getInput());
            if (job.getResult() != null) {
                entityManager.remove(job.getResult());
            }
        }));
    }

    @Test
    void createdJobEndsCompletedWithItsResult() {
        AtomicBoolean transactionDuringProcessing = new AtomicBoolean(true);
        when(processor.process(any())).thenAnswer(invocation -> {
            transactionDuringProcessing.set(TransactionSynchronizationManager.isActualTransactionActive());
            return PdfJobResult.builder().title("ciao").description("descrizione").build();
        });

        Job job = createAndAwaitEnd();

        assertThat(job.getStatus()).isEqualTo(StatusJob.COMPLETED);
        assertThat(job.getResult()).isInstanceOf(PdfJobResult.class);
        assertThat(job.getFailureReason()).isNull();
        assertThat(transactionDuringProcessing).isFalse();
    }

    @Test
    void createdJobEndsFailedWithTheProcessorReason() {
        when(processor.process(any())).thenThrow(new JobProcessingException("font non disponibile"));

        Job job = createAndAwaitEnd();

        assertThat(job.getStatus()).isEqualTo(StatusJob.FAILED);
        assertThat(job.getFailureReason()).isEqualTo("font non disponibile");
        assertThat(job.getResult()).isNull();
    }

    @Test
    void unexpectedErrorEndsFailedWithoutExposingInternalDetails() {
        when(processor.process(any())).thenThrow(new IllegalStateException("dettaglio interno"));

        Job job = createAndAwaitEnd();

        assertThat(job.getStatus()).isEqualTo(StatusJob.FAILED);
        assertThat(job.getFailureReason()).isEqualTo("Errore imprevisto durante l'elaborazione");
    }

    private Job createAndAwaitEnd() {
        long id = jobService.createPdfJob(new CreatePdfJobRequest("job1", "ciao", "corpo")).getId();
        createdJobs.add(id);
        await().atMost(Duration.ofSeconds(10)).until(() -> {
            StatusJob status = jobService.findById(id).getStatus();
            return status == StatusJob.COMPLETED || status == StatusJob.FAILED;
        });
        return jobService.findById(id);
    }
}
