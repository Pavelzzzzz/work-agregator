package com.vacancyscout.dto;

import com.vacancyscout.model.Application;
import java.time.LocalDateTime;
import java.util.UUID;

/** An application joined with its vacancy so the UI can render it without extra round-trips. */
public record ApplicationView(
    UUID id,
    UUID vacancyId,
    String vacancyTitle,
    String companyName,
    String vacancyUrl,
    String status,
    String coverLetter,
    LocalDateTime sentAt,
    LocalDateTime createdAt) {

  public static ApplicationView of(
      Application application, String title, String company, String url) {
    return new ApplicationView(
        application.id(),
        application.vacancyId(),
        title,
        company,
        url,
        application.status(),
        application.coverLetter(),
        application.sentAt(),
        application.createdAt());
  }
}
