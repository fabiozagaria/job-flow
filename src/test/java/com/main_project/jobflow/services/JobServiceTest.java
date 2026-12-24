package com.main_project.jobflow.services;

import com.main_project.jobflow.dto.CreateAudioJobRequest;
import com.main_project.jobflow.dto.CreateImageJobRequest;
import com.main_project.jobflow.dto.CreatePdfJobRequest;
import com.main_project.jobflow.events.JobCreatedEvent;
import com.main_project.jobflow.exception.JobNotFoundException;
import com.main_project.jobflow.exception.StatusJobNotAllowedException;
import com.main_project.jobflow.models.Job;
import com.main_project.jobflow.models.StatusJob;
import com.main_project.jobflow.models.inputs.AudioJobInput;
import com.main_project.jobflow.models.inputs.ImageJobInput;
import com.main_project.jobflow.models.inputs.PdfJobInput;
import com.main_project.jobflow.models.results.PdfJobResult;
import com.main_project.jobflow.repository.JobRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private JobService jobService;

    @Test
    void createPdfJob_savesJobInCreatedStatusWithPdfInput() {
        when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

        Job result = jobService.createPdfJob(new CreatePdfJobRequest("job1", "titolo", "corpo"));

        ArgumentCaptor<Job> captor = ArgumentCaptor.forClass(Job.class);
        verify(jobRepository).save(captor.capture());
        Job saved = captor.getValue();

        assertThat(saved.getName()).isEqualTo("job1");
        assertThat(saved.getStatus()).isEqualTo(StatusJob.CREATED);
        assertThat(saved.getInput()).isInstanceOf(PdfJobInput.class);
        PdfJobInput input = (PdfJobInput) saved.getInput();
        assertThat(input.getTitle()).isEqualTo("titolo");
        assertThat(input.getTextBody()).isEqualTo("corpo");
        assertThat(result).isSameAs(saved);
    }

    @Test
    void createPdfJob_publishesJobCreatedEventWithSavedId() {
        when(jobRepository.save(any(Job.class))).thenAnswer(inv -> {
            Job j = inv.getArgument(0);
            j.setId(7L);
            return j;
        });

        jobService.createPdfJob(new CreatePdfJobRequest("job1", "titolo", "corpo"));

        verify(eventPublisher).publishEvent(new JobCreatedEvent(7L));
    }

    @Test
    void createImageJob_savesJobInCreatedStatusWithImageInput() {
        when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

        Job saved = jobService.createImageJob(new CreateImageJobRequest("job1", "foto.jpg"));

        assertThat(saved.getName()).isEqualTo("job1");
        assertThat(saved.getStatus()).isEqualTo(StatusJob.CREATED);
        assertThat(saved.getInput()).isInstanceOfSatisfying(ImageJobInput.class,
                input -> assertThat(input.getFileName()).isEqualTo("foto.jpg"));
    }

    @Test
    void createAudioJob_savesJobInCreatedStatusWithAudioInput() {
        when(jobRepository.save(any(Job.class))).thenAnswer(inv -> inv.getArgument(0));

        Job saved = jobService.createAudioJob(new CreateAudioJobRequest("job1", "https://youtu.be/dQw4w9WgXcQ"));

        assertThat(saved.getName()).isEqualTo("job1");
        assertThat(saved.getStatus()).isEqualTo(StatusJob.CREATED);
        assertThat(saved.getInput()).isInstanceOfSatisfying(AudioJobInput.class,
                input -> assertThat(input.getUrl()).isEqualTo("https://youtu.be/dQw4w9WgXcQ"));
    }

    @Test
    void findById_returnsJobWhenPresent() {
        Job job = Job.builder().id(1L).name("job1").status(StatusJob.CREATED).build();
        when(jobRepository.findById(1L)).thenReturn(Optional.of(job));

        assertThat(jobService.findById(1L)).isSameAs(job);
    }

    @Test
    void findById_throwsWhenMissing() {
        when(jobRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> jobService.findById(99L))
                .isInstanceOf(JobNotFoundException.class);
    }

    @Test
    void markAsProcessing_movesCreatedJobToProcessing() {
        Job job = Job.builder().id(1L).name("job1").status(StatusJob.CREATED).build();
        when(jobRepository.findById(1L)).thenReturn(Optional.of(job));
        PdfJobInput input = PdfJobInput.builder().title("titolo").textBody("corpo").build();
        job.setInput(input);
        assertThat(jobService.markAsProcessing(job.getId())).isSameAs(input);
        assertThat(job.getStatus()).isEqualTo(StatusJob.PROCESSING);

    }

    @Test
    void markAsProcessing_throwsExceptionWhenStatusIsNotCreated() {
        Job job = Job.builder()
                .id(1L)
                .name("job1")
                .status(StatusJob.PROCESSING)
                .build();

        when(jobRepository.findById(1L)).thenReturn(Optional.of(job));
        assertThatThrownBy(()-> jobService.markAsProcessing(1L))
                .isInstanceOf(StatusJobNotAllowedException.class)
                .hasMessageContaining("Job " + job.getId() + " non è in CREATED ma in " + job.getStatus());
    }

    @Test
    void markAsCompleted_storesResultAndMovesProcessingJobToCompleted() {
        Job job = jobIn(StatusJob.PROCESSING);
        PdfJobResult result = PdfJobResult.builder().title("titolo").description("descrizione").build();

        jobService.markAsCompleted(1L, result);

        assertThat(job.getStatus()).isEqualTo(StatusJob.COMPLETED);
        assertThat(job.getResult()).isSameAs(result);
        assertThat(job.getFailureReason()).isNull();
    }

    @Test
    void markAsFailed_storesReasonAndMovesProcessingJobToFailed() {
        Job job = jobIn(StatusJob.PROCESSING);

        jobService.markAsFailed(1L, "font non disponibile");

        assertThat(job.getStatus()).isEqualTo(StatusJob.FAILED);
        assertThat(job.getFailureReason()).isEqualTo("font non disponibile");
        assertThat(job.getResult()).isNull();
    }

    @ParameterizedTest
    @EnumSource(value = StatusJob.class, names = "PROCESSING", mode = EnumSource.Mode.EXCLUDE)
    void markAsCompleted_rejectsJobNotInProcessing(StatusJob status) {
        Job job = jobIn(status);
        PdfJobResult result = PdfJobResult.builder().title("titolo").description("descrizione").build();

        assertThatThrownBy(() -> jobService.markAsCompleted(1L, result))
                .isInstanceOf(StatusJobNotAllowedException.class)
                .hasMessageContaining("non è in PROCESSING ma in " + status);
        assertThat(job.getStatus()).isEqualTo(status);
        assertThat(job.getResult()).isNull();
    }

    @ParameterizedTest
    @EnumSource(value = StatusJob.class, names = "PROCESSING", mode = EnumSource.Mode.EXCLUDE)
    void markAsFailed_rejectsJobNotInProcessing(StatusJob status) {
        Job job = jobIn(status);

        assertThatThrownBy(() -> jobService.markAsFailed(1L, "font non disponibile"))
                .isInstanceOf(StatusJobNotAllowedException.class)
                .hasMessageContaining("non è in PROCESSING ma in " + status);
        assertThat(job.getStatus()).isEqualTo(status);
        assertThat(job.getFailureReason()).isNull();
    }

    @Test
    void markAsCompleted_rejectsMissingResult() {
        assertThatThrownBy(() -> jobService.markAsCompleted(1L, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void markAsFailed_rejectsMissingReason(String reason) {
        assertThatThrownBy(() -> jobService.markAsFailed(1L, reason))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private Job jobIn(StatusJob status) {
        Job job = Job.builder().id(1L).name("job1").status(status).build();
        when(jobRepository.findById(1L)).thenReturn(Optional.of(job));
        return job;
    }
}
