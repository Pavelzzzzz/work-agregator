package com.vacancyscout.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Table;

@Table("companies")
public record Company(
    @Id UUID id,
    String name,
    String careersUrl,
    String websiteUrl,
    String description,
    @JsonProperty("active") boolean isActive,
    LocalDateTime lastScanAt,
    String scanStatus,
    String scanError,
    LocalDateTime createdAt,
    LocalDateTime updatedAt)
    implements Persistable<UUID> {

  @Transient
  @JsonIgnore
  @Override
  public boolean isNew() {
    return true;
  }

  @Override
  public UUID getId() {
    return id;
  }

  public static Builder builder() {
    return new Builder();
  }

  public static final class Builder {
    private UUID id;
    private String name;
    private String careersUrl;
    private String websiteUrl;
    private String description;
    private boolean isActive = true;
    private LocalDateTime lastScanAt;
    private String scanStatus;
    private String scanError;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private Builder() {}

    public Builder id(UUID v) {
      this.id = v;
      return this;
    }

    public Builder name(String v) {
      this.name = v;
      return this;
    }

    public Builder careersUrl(String v) {
      this.careersUrl = v;
      return this;
    }

    public Builder websiteUrl(String v) {
      this.websiteUrl = v;
      return this;
    }

    public Builder description(String v) {
      this.description = v;
      return this;
    }

    public Builder isActive(boolean v) {
      this.isActive = v;
      return this;
    }

    public Builder lastScanAt(LocalDateTime v) {
      this.lastScanAt = v;
      return this;
    }

    public Builder scanStatus(String v) {
      this.scanStatus = v;
      return this;
    }

    public Builder scanError(String v) {
      this.scanError = v;
      return this;
    }

    public Builder createdAt(LocalDateTime v) {
      this.createdAt = v;
      return this;
    }

    public Builder updatedAt(LocalDateTime v) {
      this.updatedAt = v;
      return this;
    }

    public Company build() {
      return new Company(
          id,
          name,
          careersUrl,
          websiteUrl,
          description,
          isActive,
          lastScanAt,
          scanStatus,
          scanError,
          createdAt,
          updatedAt);
    }
  }
}
