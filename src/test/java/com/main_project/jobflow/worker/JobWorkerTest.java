package com.main_project.jobflow.worker;

import com.main_project.jobflow.events.JobCreatedEvent;
import com.main_project.jobflow.models.inputs.ImageJobInput;
import com.main_project.jobflow.processors.ProcessorRegistry;
import com.main_project.jobflow.services.JobService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JobWorkerTest {

    @Test
    void inputWithoutProcessorEndsFailedInsteadOfStayingInProcessing() {
        JobService jobService = mock(JobService.class);
        when(jobService.markAsProcessing(1L)).thenReturn(new ImageJobInput());
        JobWorker worker = new JobWorker(jobService, new ProcessorRegistry(List.of()));

        worker.handleJobCreated(new JobCreatedEvent(1L));

        verify(jobService).markAsFailed(1L, "Errore imprevisto durante l'elaborazione");
    }
}
