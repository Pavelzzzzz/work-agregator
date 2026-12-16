package com.vacancyscout.model;

import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Table;

/** A job application: the vacancy, its current cover letter and delivery status. */
@Table("applications")
public record Application(
    @Id UUID id,
    UUID userId,
    UUID vacancyId,
    String status,
    String coverLetter,
    LocalDateTime sentAt,
    LocalDateTime createdAt,
    LocalDateTime updatedAt)
    implements Persistable<UUID> {

  /** Cover letter generated but not sent yet. */
  public static final String STATUS_DRAFT = "DRAFT";

  /** Application marked as sent by the user. */
  public static final String STATUS_SENT = "SENT";

  @Transient
  @Override
  public boolean isNew() {
    return true;
  }

  @Override
  public UUID getId() {
    return id;
  }
}
