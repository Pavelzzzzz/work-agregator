package com.vacancyscout.model;

import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Table;

/** An uploaded resume; {@code content} holds the extracted plain text. */
@Table("resumes")
public record Resume(
    @Id UUID id,
    UUID userId,
    String fileName,
    String filePath,
    String content,
    LocalDateTime createdAt,
    LocalDateTime updatedAt)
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
