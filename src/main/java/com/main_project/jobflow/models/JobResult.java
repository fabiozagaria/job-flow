package com.main_project.jobflow.models;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "job_results")
@Inheritance(strategy = InheritanceType.JOINED)

@NoArgsConstructor
public abstract class JobResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

}
