package com.main_project.jobflow.controllers;

import com.main_project.jobflow.exception.GlobalExceptionHandler;
import com.main_project.jobflow.exception.JobNotFoundException;
import com.main_project.jobflow.exception.StatusJobNotAllowedException;
import com.main_project.jobflow.mapper.JobMapperImpl;
import com.main_project.jobflow.models.Job;
import com.main_project.jobflow.models.StatusJob;
import com.main_project.jobflow.models.results.AudioJobResult;
import com.main_project.jobflow.models.results.ImageJobResult;
import com.main_project.jobflow.models.results.PdfJobResult;
import com.main_project.jobflow.dto.CreateAudioJobRequest;
import com.main_project.jobflow.dto.CreateImageJobRequest;
import com.main_project.jobflow.dto.CreatePdfJobRequest;
import com.main_project.jobflow.services.JobService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(JobController.class)
@Import({GlobalExceptionHandler.class, JobMapperImpl.class})
class JobControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JobService jobService;

    @Test
    void getById_returnsJob() throws Exception {
        when(jobService.findById(1L)).thenReturn(
                Job.builder().id(1L).name("job1").status(StatusJob.CREATED).build());

        mockMvc.perform(get("/jobs/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("job1"))
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.result").value(nullValue()));
    }

    @Test
    void getById_returnsResultOfCompletedJob() throws Exception {
        when(jobService.findById(4L)).thenReturn(Job.builder()
                .id(4L).name("job4").status(StatusJob.COMPLETED)
                .result(PdfJobResult.builder().title("ciao").description("descrizione").build())
                .build());

        mockMvc.perform(get("/jobs/4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.result.title").value("ciao"))
                .andExpect(jsonPath("$.result.description").value("descrizione"));
    }

    @Test
    void getById_returnsFailureReasonOfFailedJob() throws Exception {
        when(jobService.findById(2L)).thenReturn(Job.builder()
                .id(2L).name("job2").status(StatusJob.FAILED).failureReason("font non disponibile").build());

        mockMvc.perform(get("/jobs/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureReason").value("font non disponibile"));
    }

    @Test
    void statusConflict_returns409() throws Exception {
        // Nessun endpoint cambia lo stato: il service finto lancia l'eccezione per provare l'handler.
        when(jobService.findById(3L)).thenThrow(new StatusJobNotAllowedException("transizione non ammessa"));

        mockMvc.perform(get("/jobs/3"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorName").value("STATUS_JOB_NOT_ALLOWED"))
                .andExpect(jsonPath("$.msg").value("transizione non ammessa"));
    }

    @Test
    void getById_returns404WhenMissing() throws Exception {
        when(jobService.findById(99L)).thenThrow(new JobNotFoundException("Id non trovato!"));

        mockMvc.perform(get("/jobs/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorName").value("JOB_NOT_FOUND"))
                .andExpect(jsonPath("$.path").value("/jobs/99"))
                .andExpect(jsonPath("$.msg").value("Id non trovato!"));
    }

    @Test
    void post_createsJobAndReturnsLocation() throws Exception {
        when(jobService.createPdfJob(any(CreatePdfJobRequest.class))).thenReturn(
                Job.builder().id(5L).name("job1").status(StatusJob.CREATED).build());

        mockMvc.perform(post("/jobs/pdf")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"job1","title":"titolo","textBody":"corpo"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/jobs/5"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.status").value("CREATED"));
    }

    @Test
    void post_returns400OnBlankName() throws Exception {
        mockMvc.perform(post("/jobs/pdf")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","title":"titolo","textBody":"corpo"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void post_returns400OnTooLongTitle() throws Exception {
        String longTitle = "x".repeat(26);
        mockMvc.perform(post("/jobs/pdf")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"job1","title":"%s","textBody":"corpo"}
                                """.formatted(longTitle)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postImage_createsJobAndReturnsLocation() throws Exception {
        when(jobService.createImageJob(new CreateImageJobRequest("job1", "foto.jpg"))).thenReturn(
                Job.builder().id(6L).name("job1").status(StatusJob.CREATED).build());

        mockMvc.perform(post("/jobs/image")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"job1","fileName":"foto.jpg"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/jobs/6"))
                .andExpect(jsonPath("$.id").value(6));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "foto.png", ".jpg", "fotojpg"})
    void postImage_returns400WhenFileIsNotJpg(String fileName) throws Exception {
        mockMvc.perform(post("/jobs/image")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"job1","fileName":"%s"}
                                """.formatted(fileName)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getById_returnsResultOfCompletedImageJob() throws Exception {
        when(jobService.findById(7L)).thenReturn(Job.builder()
                .id(7L).name("job7").status(StatusJob.COMPLETED)
                .result(ImageJobResult.builder().description("descrizione").build())
                .build());

        mockMvc.perform(get("/jobs/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.description").value("descrizione"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=10s",
            "https://youtu.be/dQw4w9WgXcQ"})
    void postAudio_createsJobAndReturnsLocation(String url) throws Exception {
        when(jobService.createAudioJob(new CreateAudioJobRequest("job1", url))).thenReturn(
                Job.builder().id(8L).name("job1").status(StatusJob.CREATED).build());

        mockMvc.perform(post("/jobs/audio")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"job1","url":"%s"}
                                """.formatted(url)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/jobs/8"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "https://example.com/watch?v=dQw4w9WgXcQ",
            "https://youtube.com.example.com/watch?v=dQw4w9WgXcQ",
            "http://youtu.be/dQw4w9WgXcQ",
            "https://youtu.be/corto"})
    void postAudio_returns400WhenUrlIsNotAYouTubeVideo(String url) throws Exception {
        mockMvc.perform(post("/jobs/audio")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"job1","url":"%s"}
                                """.formatted(url)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getById_returnsResultOfCompletedAudioJob() throws Exception {
        when(jobService.findById(9L)).thenReturn(Job.builder()
                .id(9L).name("job9").status(StatusJob.COMPLETED)
                .result(AudioJobResult.builder().description("descrizione").build())
                .build());

        mockMvc.perform(get("/jobs/9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.description").value("descrizione"));
    }
}
