package com.vacancyscout.model;

import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Table;

/** Immutable audit trail of cover-letter versions for an application. */
@Table("application_history")
public record ApplicationHistory(
    @Id UUID id, UUID applicationId, String coverLetter, Integer version, LocalDateTime createdAt)
    implements Persistable<UUID> {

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
