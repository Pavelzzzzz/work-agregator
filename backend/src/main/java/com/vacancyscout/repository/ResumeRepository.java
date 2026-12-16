package com.vacancyscout.repository;

import com.vacancyscout.model.Resume;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface ResumeRepository extends R2dbcRepository<Resume, UUID> {
  Flux<Resume> findByUserIdOrderByCreatedAtDesc(UUID userId);

  Mono<Resume> findByIdAndUserId(UUID id, UUID userId);

  Mono<Void> deleteByIdAndUserId(UUID id, UUID userId);
}
