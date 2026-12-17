package com.vacancyscout.exception;

import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps domain exceptions to HTTP responses for every controller. */
@RestControllerAdvice
public class GlobalExceptionHandler {

  /** Body returned when domain code rejects a request. */
  public record ErrorResponse(Instant timestamp, int status, String message) {}

  @ExceptionHandler(EntityNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleNotFound(EntityNotFoundException e) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(new ErrorResponse(Instant.now(), HttpStatus.NOT_FOUND.value(), e.getMessage()));
  }
}
