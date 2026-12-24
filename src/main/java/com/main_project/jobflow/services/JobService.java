package com.main_project.jobflow.services;

import com.main_project.jobflow.dto.CreateAudioJobRequest;
import com.main_project.jobflow.dto.CreateImageJobRequest;
import com.main_project.jobflow.dto.CreatePdfJobRequest;
import com.main_project.jobflow.events.JobCreatedEvent;
import com.main_project.jobflow.exception.JobNotFoundException;
import com.main_project.jobflow.exception.StatusJobNotAllowedException;
import com.main_project.jobflow.models.Job;
import com.main_project.jobflow.models.JobInput;
import com.main_project.jobflow.models.JobResult;
import com.main_project.jobflow.models.StatusJob;

import com.main_project.jobflow.models.inputs.AudioJobInput;
import com.main_project.jobflow.models.inputs.ImageJobInput;
import com.main_project.jobflow.models.inputs.PdfJobInput;
import com.main_project.jobflow.repository.JobRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class JobService {
    private final JobRepository jobRepository;
    private final ApplicationEventPublisher applicationEventPublisher;

    @Transactional
    public Job createPdfJob(CreatePdfJobRequest request) {
        PdfJobInput input = PdfJobInput.builder()
                .title(request.title())
                .textBody(request.textBody())
                .build();

        return create(request.name(), input);
    }

    @Transactional
    public Job createImageJob(CreateImageJobRequest request) {
        ImageJobInput input = ImageJobInput.builder()
                .fileName(request.fileName())
                .build();

        return create(request.name(), input);
    }

    @Transactional
    public Job createAudioJob(CreateAudioJobRequest request) {
        AudioJobInput input = AudioJobInput.builder()
                .url(request.url())
                .build();

        return create(request.name(), input);
    }

    @Transactional(readOnly = true)
    public Job findById(long id) {
        return jobRepository.findById(id)
                .orElseThrow( ()-> new JobNotFoundException("Id non trovato!"));
    }

    @Transactional
    public JobInput markAsProcessing(long jobId) {
        var job = findJobIn(jobId, StatusJob.CREATED);
        job.setStatus(StatusJob.PROCESSING);
        return job.getInput();
    }

    @Transactional
    public void markAsCompleted(long jobId, JobResult result) {
        if (result == null) {
            throw new IllegalArgumentException("Un job completato deve avere un risultato");
        }
        var job = findJobIn(jobId, StatusJob.PROCESSING);
        job.setResult(result);
        job.setStatus(StatusJob.COMPLETED);
    }

    @Transactional
    public void markAsFailed(long jobId, String failureReason) {
        if (failureReason == null || failureReason.isBlank()) {
            throw new IllegalArgumentException("Un job fallito deve avere un motivo");
        }
        var job = findJobIn(jobId, StatusJob.PROCESSING);
        job.setFailureReason(failureReason);
        job.setStatus(StatusJob.FAILED);
    }

    private Job create(String name, JobInput input) {
        Job job = jobRepository.save(Job.builder()
                .name(name)
                .status(StatusJob.CREATED)
                .input(input)
                .build());
        applicationEventPublisher.publishEvent(new JobCreatedEvent(job.getId()));
        return job;
    }

    private Job findJobIn(long jobId, StatusJob expected) {
        var job = findById(jobId);
        if (job.getStatus() != expected) {
            throw new StatusJobNotAllowedException(
                    "Job " + jobId + " non è in " + expected + " ma in " + job.getStatus());
        }
        return job;
    }
}
