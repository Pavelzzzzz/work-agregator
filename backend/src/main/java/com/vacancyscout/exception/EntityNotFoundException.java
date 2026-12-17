package com.vacancyscout.exception;

/** Signals that a requested resource does not exist; the web layer maps it to HTTP 404. */
public class EntityNotFoundException extends RuntimeException {

  public EntityNotFoundException(String message) {
    super(message);
  }
}
