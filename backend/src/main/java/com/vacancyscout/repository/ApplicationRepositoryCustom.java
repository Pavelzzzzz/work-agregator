package com.vacancyscout.repository;

import java.time.LocalDateTime;
import java.util.UUID;
import reactor.core.publisher.Mono;

/** Custom write operations for {@link Application} that derived queries cannot express. */
public interface ApplicationRepositoryCustom {
  Mono<Boolean> markSent(UUID id, LocalDateTime sentAt);

  Mono<Boolean> updateCoverLetter(UUID id, String coverLetter);
}
