package com.main_project.jobflow.controllers;

import com.main_project.jobflow.dto.CreateAudioJobRequest;
import com.main_project.jobflow.dto.CreateImageJobRequest;
import com.main_project.jobflow.dto.CreatePdfJobRequest;
import com.main_project.jobflow.dto.JobResponse;
import com.main_project.jobflow.mapper.JobMapper;
import com.main_project.jobflow.models.Job;
import com.main_project.jobflow.services.JobService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/jobs")
@RequiredArgsConstructor
public class JobController {
    private final JobService jobService;
    private final JobMapper jobMapper;

    @GetMapping("/{id}")
    public JobResponse getById(
            @PathVariable long id
    ) {
        return jobMapper.toResponse(jobService.findById(id));
    }

    @PostMapping("/pdf")
    public ResponseEntity<JobResponse> createPdfJob(@Valid @RequestBody CreatePdfJobRequest request) {
        return created(jobService.createPdfJob(request));
    }

    @PostMapping("/image")
    public ResponseEntity<JobResponse> createImageJob(@Valid @RequestBody CreateImageJobRequest request) {
        return created(jobService.createImageJob(request));
    }

    @PostMapping("/audio")
    public ResponseEntity<JobResponse> createAudioJob(@Valid @RequestBody CreateAudioJobRequest request) {
        return created(jobService.createAudioJob(request));
    }

    // Non fromCurrentRequest(): darebbe /jobs/pdf/{id}, mentre il job si legge da /jobs/{id}.
    private ResponseEntity<JobResponse> created(Job job) {
        return ResponseEntity
                .created(ServletUriComponentsBuilder
                        .fromCurrentContextPath()
                        .path("/jobs/{id}")
                        .buildAndExpand(job.getId())
                        .toUri())
                .body(jobMapper.toResponse(job));
    }

}
