package com.main_project.jobflow.exception;

public class StatusJobNotAllowedException extends RuntimeException {
    public StatusJobNotAllowedException(String message) {
        super(message);
    }
}
