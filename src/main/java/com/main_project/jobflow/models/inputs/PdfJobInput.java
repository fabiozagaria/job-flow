package com.main_project.jobflow.models.inputs;

import com.main_project.jobflow.models.JobInput;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Table(name = "pdf_job_inputs")

@AllArgsConstructor
@NoArgsConstructor
@Builder
@Getter
@Setter
public class PdfJobInput extends JobInput {

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 500)
    private String textBody;
}
