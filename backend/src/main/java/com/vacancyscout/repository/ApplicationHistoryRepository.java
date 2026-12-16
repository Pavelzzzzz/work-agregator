package com.vacancyscout.repository;

import com.vacancyscout.model.ApplicationHistory;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface ApplicationHistoryRepository extends R2dbcRepository<ApplicationHistory, UUID> {
  Flux<ApplicationHistory> findByApplicationIdOrderByVersionDesc(UUID applicationId);

  Mono<ApplicationHistory> findFirstByApplicationIdOrderByVersionDesc(UUID applicationId);

  Mono<Void> deleteByApplicationId(UUID applicationId);
}
