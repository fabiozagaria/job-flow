package com.main_project.jobflow.services;

import com.main_project.jobflow.dto.CreatePdfJobRequest;
import com.main_project.jobflow.models.Job;
import com.main_project.jobflow.models.StatusJob;
import com.main_project.jobflow.models.inputs.PdfJobInput;
import com.main_project.jobflow.models.results.PdfJobResult;
import com.main_project.jobflow.repository.JobRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

// Serve PostgreSQL: un mock del repository non si accorge se il mapping JPA non salva il risultato.
// La transazione del test viene annullata alla fine, quindi nel database non resta niente.
@SpringBootTest
@Transactional
class JobServiceIntegrationTest {

    @Autowired
    private JobService jobService;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void markAsCompleted_persistsTheResult() {
        long id = processingJob();

        jobService.markAsCompleted(id, PdfJobResult.builder().title("titolo").description("descrizione").build());
        Job reloaded = reload(id);

        assertThat(reloaded.getStatus()).isEqualTo(StatusJob.COMPLETED);
        assertThat(reloaded.getResult()).isInstanceOfSatisfying(PdfJobResult.class,
                result -> assertThat(result.getDescription()).isEqualTo("descrizione"));
    }

    @Test
    void markAsFailed_persistsTheReason() {
        long id = processingJob();

        jobService.markAsFailed(id, "font non disponibile");
        Job reloaded = reload(id);

        assertThat(reloaded.getStatus()).isEqualTo(StatusJob.FAILED);
        assertThat(reloaded.getFailureReason()).isEqualTo("font non disponibile");
    }

    @Test
    void createPdfJob_persistsTheLongestTextAllowedByTheRequest() {
        String longestText = "x".repeat(500);

        long id = jobService.createPdfJob(new CreatePdfJobRequest("job1", "titolo", longestText)).getId();

        assertThat(reload(id).getInput()).isInstanceOfSatisfying(PdfJobInput.class,
                input -> assertThat(input.getTextBody()).isEqualTo(longestText));
    }

    private long processingJob() {
        return jobRepository.save(Job.builder().name("job1").status(StatusJob.PROCESSING).build()).getId();
    }

    private Job reload(long id) {
        entityManager.flush();
        entityManager.clear();
        return jobRepository.findById(id).orElseThrow();
    }
}
