package com.main_project.jobflow.processors;

// Fallimento previsto del lavoro: il messaggio è pensato per essere letto dal client.
public class JobProcessingException extends RuntimeException {
    public JobProcessingException(String message) {
        super(message);
    }
}
