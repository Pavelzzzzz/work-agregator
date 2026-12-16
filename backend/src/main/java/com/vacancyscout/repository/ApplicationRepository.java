package com.vacancyscout.repository;

import com.vacancyscout.model.Application;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface ApplicationRepository
    extends R2dbcRepository<Application, UUID>, ApplicationRepositoryCustom {
  Flux<Application> findByUserIdOrderByCreatedAtDesc(UUID userId);

  Mono<Application> findByIdAndUserId(UUID id, UUID userId);

  Mono<Application> findFirstByUserIdAndVacancyIdOrderByCreatedAtDesc(UUID userId, UUID vacancyId);

  Mono<Void> deleteByIdAndUserId(UUID id, UUID userId);
}
