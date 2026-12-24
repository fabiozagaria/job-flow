package com.main_project.jobflow.mapper;

import com.main_project.jobflow.dto.AudioJobResultResponse;
import com.main_project.jobflow.dto.ImageJobResultResponse;
import com.main_project.jobflow.dto.JobResponse;
import com.main_project.jobflow.dto.JobResultResponse;
import com.main_project.jobflow.dto.PdfJobResultResponse;
import com.main_project.jobflow.models.Job;
import com.main_project.jobflow.models.JobResult;
import com.main_project.jobflow.models.results.AudioJobResult;
import com.main_project.jobflow.models.results.ImageJobResult;
import com.main_project.jobflow.models.results.PdfJobResult;
import org.mapstruct.Mapper;
import org.mapstruct.SubclassExhaustiveStrategy;
import org.mapstruct.SubclassMapping;

// RUNTIME_EXCEPTION: un risultato di tipo non mappato deve dare errore, non sparire dalla risposta.
@Mapper(componentModel = "spring", subclassExhaustiveStrategy = SubclassExhaustiveStrategy.RUNTIME_EXCEPTION)
public interface JobMapper {
    JobResponse toResponse(Job job);

    @SubclassMapping(source = PdfJobResult.class, target = PdfJobResultResponse.class)
    @SubclassMapping(source = ImageJobResult.class, target = ImageJobResultResponse.class)
    @SubclassMapping(source = AudioJobResult.class, target = AudioJobResultResponse.class)
    JobResultResponse toResultResponse(JobResult result);

    PdfJobResultResponse toPdfResultResponse(PdfJobResult result);

    ImageJobResultResponse toImageResultResponse(ImageJobResult result);

    AudioJobResultResponse toAudioResultResponse(AudioJobResult result);
}
