package com.vacancyscout.repository;

import com.vacancyscout.model.Vacancy;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Repository
public interface VacancyRepository extends R2dbcRepository<Vacancy, UUID>, VacancyRepositoryCustom {
  Mono<Boolean> existsBySourceNameAndSourceId(String sourceName, String sourceId);

  Mono<Vacancy> findFirstByCompanyNameAndIsActiveTrueOrderByPostedAtDesc(String companyName);
}
