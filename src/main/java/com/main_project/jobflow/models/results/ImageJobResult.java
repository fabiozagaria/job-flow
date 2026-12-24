package com.main_project.jobflow.models.results;

import com.main_project.jobflow.models.JobResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Table(name = "image_job_results")

@AllArgsConstructor
@NoArgsConstructor
@Builder
@Getter
@Setter
public class ImageJobResult extends JobResult {

    @Column(nullable = false)
    private String description;
}
