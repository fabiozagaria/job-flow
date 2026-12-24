package com.main_project.jobflow.worker;

import com.main_project.jobflow.dto.CreateAudioJobRequest;
import com.main_project.jobflow.dto.CreateImageJobRequest;
import com.main_project.jobflow.dto.CreatePdfJobRequest;
import com.main_project.jobflow.dto.AudioJobResultResponse;
import com.main_project.jobflow.dto.ImageJobResultResponse;
import com.main_project.jobflow.dto.PdfJobResultResponse;
import com.main_project.jobflow.mapper.JobMapper;
import com.main_project.jobflow.models.Job;
import com.main_project.jobflow.models.StatusJob;
import com.main_project.jobflow.models.results.AudioJobResult;
import com.main_project.jobflow.models.results.ImageJobResult;
import com.main_project.jobflow.models.results.PdfJobResult;
import com.main_project.jobflow.processors.AudioJobProcessor;
import com.main_project.jobflow.processors.ImageJobProcessor;
import com.main_project.jobflow.processors.JobProcessingException;
import com.main_project.jobflow.processors.PdfJobProcessor;
import com.main_project.jobflow.services.JobService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

// Tutto il giro vero: createPdfJob -> commit -> evento -> worker -> database. Serve PostgreSQL.
// Niente @Transactional sul test: senza un commit vero l'evento AFTER_COMMIT non partirebbe.
// Per questo i job creati vanno cancellati a mano.
@SpringBootTest
class JobWorkerIntegrationTest {

    @Autowired
    private JobService jobService;

    @Autowired
    private JobMapper jobMapper;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactionTemplate;

    // Spy e non mock: il ProcessorRegistry legge inputType() all'avvio, e un mock risponderebbe null.
    @MockitoSpyBean
    private PdfJobProcessor processor;

    @MockitoSpyBean
    private ImageJobProcessor imageProcessor;

    @MockitoSpyBean
    private AudioJobProcessor audioProcessor;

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
        doAnswer(invocation -> {
            transactionDuringProcessing.set(TransactionSynchronizationManager.isActualTransactionActive());
            return PdfJobResult.builder().title("ciao").description("descrizione").build();
        }).when(processor).process(any());

        Job job = createAndAwaitEnd();

        assertThat(job.getStatus()).isEqualTo(StatusJob.COMPLETED);
        assertThat(job.getResult()).isInstanceOf(PdfJobResult.class);
        // Con un oggetto letto dal database vero: il mapper deve riconoscere il tipo concreto.
        assertThat(jobMapper.toResponse(job).result())
                .isEqualTo(new PdfJobResultResponse("ciao", "descrizione"));
        assertThat(job.getFailureReason()).isNull();
        assertThat(transactionDuringProcessing).isFalse();
    }

    @Test
    void imageJobIsHandledByTheImageProcessor() {
        doReturn(ImageJobResult.builder().description("descrizione").build()).when(imageProcessor).process(any());

        long id = jobService.createImageJob(new CreateImageJobRequest("job1", "foto.jpg")).getId();
        createdJobs.add(id);
        awaitEnd(id);
        Job job = jobService.findById(id);

        assertThat(job.getStatus()).isEqualTo(StatusJob.COMPLETED);
        assertThat(jobMapper.toResponse(job).result()).isEqualTo(new ImageJobResultResponse("descrizione"));
        verify(processor, never()).process(any());
    }

    @Test
    void audioJobIsHandledByTheAudioProcessor() {
        doReturn(AudioJobResult.builder().description("descrizione").build()).when(audioProcessor).process(any());

        long id = jobService.createAudioJob(
                new CreateAudioJobRequest("job1", "https://youtu.be/dQw4w9WgXcQ")).getId();
        createdJobs.add(id);
        awaitEnd(id);
        Job job = jobService.findById(id);

        assertThat(job.getStatus()).isEqualTo(StatusJob.COMPLETED);
        assertThat(jobMapper.toResponse(job).result()).isEqualTo(new AudioJobResultResponse("descrizione"));
        verify(processor, never()).process(any());
        verify(imageProcessor, never()).process(any());
    }

    @Test
    void createdJobEndsFailedWithTheProcessorReason() {
        doThrow(new JobProcessingException("font non disponibile")).when(processor).process(any());

        Job job = createAndAwaitEnd();

        assertThat(job.getStatus()).isEqualTo(StatusJob.FAILED);
        assertThat(job.getFailureReason()).isEqualTo("font non disponibile");
        assertThat(job.getResult()).isNull();
    }

    @Test
    void unexpectedErrorEndsFailedWithoutExposingInternalDetails() {
        doThrow(new IllegalStateException("dettaglio interno")).when(processor).process(any());

        Job job = createAndAwaitEnd();

        assertThat(job.getStatus()).isEqualTo(StatusJob.FAILED);
        assertThat(job.getFailureReason()).isEqualTo("Errore imprevisto durante l'elaborazione");
    }

    @Test
    void onlyFiveJobsRunAtOnceAndTheOthersWaitInArrivalOrder() {
        Semaphore release = new Semaphore(0);
        doAnswer(invocation -> {
            release.tryAcquire(10, TimeUnit.SECONDS);
            return PdfJobResult.builder().title("ciao").description("descrizione").build();
        }).when(processor).process(any());

        for (int i = 0; i < 7; i++) {
            createJob();
        }

        try {
            // during(): la situazione deve restare così, non solo passarci per un istante.
            await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
                assertThat(createdJobs.subList(0, 5)).allSatisfy(id -> assertStatus(id, StatusJob.PROCESSING));
                assertThat(createdJobs.subList(5, 7)).allSatisfy(id -> assertStatus(id, StatusJob.CREATED));
            });

            // Si libera un solo posto: deve prenderlo il sesto, mentre il settimo aspetta ancora.
            release.release(1);
            await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
                assertStatus(createdJobs.get(5), StatusJob.PROCESSING);
                assertStatus(createdJobs.get(6), StatusJob.CREATED);
            });
        } finally {
            release.release(7);
        }

        createdJobs.forEach(id -> awaitEnd(id));
        assertThat(createdJobs).allSatisfy(id -> assertStatus(id, StatusJob.COMPLETED));
    }

    private void assertStatus(long id, StatusJob expected) {
        assertThat(jobService.findById(id).getStatus()).isEqualTo(expected);
    }

    private Job createAndAwaitEnd() {
        long id = createJob();
        awaitEnd(id);
        return jobService.findById(id);
    }

    private long createJob() {
        long id = jobService.createPdfJob(new CreatePdfJobRequest("job1", "ciao", "corpo")).getId();
        createdJobs.add(id);
        return id;
    }

    private void awaitEnd(long id) {
        await().atMost(Duration.ofSeconds(10)).until(() -> {
            StatusJob status = jobService.findById(id).getStatus();
            return status == StatusJob.COMPLETED || status == StatusJob.FAILED;
        });
    }
}
