package com.main_project.jobflow.models.results;

import com.main_project.jobflow.models.JobResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Table(name = "pdf_job_results")

@AllArgsConstructor
@NoArgsConstructor
@Builder
@Getter
@Setter
public class PdfJobResult extends JobResult {

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String description;
}
