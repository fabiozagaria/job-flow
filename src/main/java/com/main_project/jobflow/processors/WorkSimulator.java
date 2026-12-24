package com.main_project.jobflow.processors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

// Finge un lavoro lungo: aspetta e poi riesce o fallisce a caso. Comune a tutti i processor simulati.
@Component
public class WorkSimulator {

    private final Duration delay;
    private final double failureRate;

    public WorkSimulator(@Value("${jobflow.processor.delay}") Duration delay,
                         @Value("${jobflow.processor.failure-rate}") double failureRate) {
        this.delay = delay;
        this.failureRate = failureRate;
    }

    public void run(List<String> failureReasons) {
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new JobProcessingException("Elaborazione interrotta");
        }

        // nextDouble() sta in [0, 1): con 0 non fallisce mai, con 1 fallisce sempre.
        if (ThreadLocalRandom.current().nextDouble() < failureRate) {
            int index = ThreadLocalRandom.current().nextInt(failureReasons.size());
            throw new JobProcessingException(failureReasons.get(index));
        }
    }
}
