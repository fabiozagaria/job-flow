package com.main_project.jobflow.models;

import jakarta.persistence.*;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "job_inputs")
@Inheritance(strategy = InheritanceType.JOINED)

@NoArgsConstructor
public abstract class JobInput {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
}
