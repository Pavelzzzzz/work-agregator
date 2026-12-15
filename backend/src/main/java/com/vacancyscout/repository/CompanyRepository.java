package com.vacancyscout.repository;

import com.vacancyscout.model.Company;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

@Repository
public interface CompanyRepository extends R2dbcRepository<Company, UUID> {
  Flux<Company> findAllByIsActiveTrue();

  Flux<Company> findByName(String name);

  Flux<Company> findByIsActiveTrueAndScanStatusOrderByCreatedAtAsc(String scanStatus);
}
