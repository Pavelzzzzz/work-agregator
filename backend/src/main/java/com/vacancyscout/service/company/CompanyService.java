package com.vacancyscout.service.company;

import com.vacancyscout.dto.SearchResponse;
import com.vacancyscout.exception.EntityNotFoundException;
import com.vacancyscout.model.Company;
import com.vacancyscout.repository.CompanyRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class CompanyService {
  private final CompanyRepository companyRepository;

  public CompanyService(CompanyRepository companyRepository) {
    this.companyRepository = companyRepository;
  }

  public Mono<SearchResponse<Company>> list(int page, int pageSize) {
    var pageable = PageRequest.of(page, pageSize, Sort.by("name").ascending());
    Mono<Long> count = companyRepository.countByIsActiveTrue();
    Mono<List<Company>> results = companyRepository.findAllByIsActiveTrue(pageable).collectList();
    return Mono.zip(count, results)
        .map(tuple -> new SearchResponse<>(tuple.getT1(), tuple.getT2(), page, pageSize));
  }

  public Mono<Company> getById(UUID id) {
    return companyRepository.findById(id);
  }

  public Mono<Company> getByName(String name) {
    // .next() defensively takes the first row: legacy databases may still hold
    // duplicates until the unique constraint migration runs.
    return companyRepository.findByName(name).next();
  }

  public Mono<Company> create(Company company) {
    // The request entity arrives with a null id and client-side timestamps, so build the new
    // entity explicitly with a fresh UUID and server-side timestamps (like resume creation).
    LocalDateTime now = LocalDateTime.now();
    Company entity =
        Company.builder()
            .id(UUID.randomUUID())
            .name(company.name())
            .careersUrl(company.careersUrl())
            .websiteUrl(company.websiteUrl())
            .description(company.description())
            .isActive(company.isActive())
            .scanStatus(CompanyScanService.STATUS_PENDING)
            .createdAt(now)
            .updatedAt(now)
            .build();
    return companyRepository.save(entity);
  }

  public Mono<Company> update(UUID id, Company company) {
    Company replacement =
        new Company(
            id,
            company.name(),
            company.careersUrl(),
            company.websiteUrl(),
            company.description(),
            company.isActive(),
            company.lastScanAt(),
            company.scanStatus(),
            company.scanError(),
            company.createdAt(),
            company.updatedAt());
    return companyRepository
        .findById(id)
        .switchIfEmpty(Mono.error(new EntityNotFoundException("Company not found: " + id)))
        .then(Mono.defer(() -> companyRepository.update(replacement)));
  }

  public Mono<Void> delete(UUID id) {
    return companyRepository
        .findById(id)
        .switchIfEmpty(Mono.error(new EntityNotFoundException("Company not found: " + id)))
        .then(Mono.defer(() -> companyRepository.deleteById(id)));
  }
}
