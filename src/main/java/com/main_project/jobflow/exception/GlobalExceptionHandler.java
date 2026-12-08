package com.main_project.jobflow.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(JobNotFoundException.class)
    public ResponseEntity<APIError> handleJobNotFound(
            JobNotFoundException exception,
            HttpServletRequest request
    ) {
        HttpStatus status = HttpStatus.NOT_FOUND;

        return ResponseEntity
                .status(status)
                .body(new APIError(
                        Error.JOB_NOT_FOUND,
                        request.getRequestURI(),
                        exception.getMessage(),
                        status,
                        Instant.now()
                ));
    }

    @ExceptionHandler(StatusJobNotAllowedException.class)
    ResponseEntity<APIError> handleStatusJobNotAllowed(
            StatusJobNotAllowedException exception
    ) {
        HttpStatus status = HttpStatus.NOT_ACCEPTABLE;
        String uri = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .build().toUri().toString();

        return ResponseEntity
                .status(status)
                .body(new APIError(
                        Error.STATUS_JOB_NOT_ALLOWED,
                        uri,
                        exception.getMessage(),
                        status,
                        Instant.now()

                ));
    }


}
