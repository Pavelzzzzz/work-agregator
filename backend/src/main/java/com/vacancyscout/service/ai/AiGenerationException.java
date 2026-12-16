package com.vacancyscout.service.ai;

/** Raised when cover-letter generation against LM Studio fails or returns nothing usable. */
public class AiGenerationException extends RuntimeException {

  public AiGenerationException(String message) {
    super(message);
  }

  public AiGenerationException(String message, Throwable cause) {
    super(message, cause);
  }
}
