package com.main_project.jobflow.models;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "jobs")

@Builder
@NoArgsConstructor
@AllArgsConstructor
@Setter
@Getter
public class Job {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @OneToOne(cascade = CascadeType.PERSIST)
    @JoinColumn(name = "input_id")
    private JobInput input;

    @OneToOne(cascade = CascadeType.PERSIST)
    @JoinColumn(name = "result_id")
    private JobResult result;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private StatusJob status;

    private String failureReason;
}
