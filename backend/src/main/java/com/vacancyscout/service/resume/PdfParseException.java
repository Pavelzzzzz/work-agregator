package com.vacancyscout.service.resume;

/** Raised when an uploaded file cannot be parsed as a PDF resume. */
public class PdfParseException extends RuntimeException {

  public PdfParseException(String message, Throwable cause) {
    super(message, cause);
  }
}
