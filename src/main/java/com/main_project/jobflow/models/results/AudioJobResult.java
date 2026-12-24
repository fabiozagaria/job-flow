package com.main_project.jobflow.models.results;

import com.main_project.jobflow.models.JobResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Table(name = "audio_job_results")

@AllArgsConstructor
@NoArgsConstructor
@Builder
@Getter
@Setter
public class AudioJobResult extends JobResult {

    @Column(nullable = false)
    private String description;
}
