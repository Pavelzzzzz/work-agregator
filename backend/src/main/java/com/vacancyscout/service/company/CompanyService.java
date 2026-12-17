package com.vacancyscout.service.company;

import com.vacancyscout.dto.SearchResponse;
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
    // Jackson deserializes with the no-arg constructor, so the entity would arrive with
    // isNew() == false and a null id. Rebuild it as a new entity, following the same
    // pattern as resume creation (explicit UUID, timestamps set here).
    LocalDateTime now = LocalDateTime.now();
    Company entity =
        Company.builder()
            .id(UUID.randomUUID())
            .name(company.getName())
            .careersUrl(company.getCareersUrl())
            .websiteUrl(company.getWebsiteUrl())
            .description(company.getDescription())
            .isActive(company.isActive())
            .scanStatus(CompanyScanService.STATUS_PENDING)
            .createdAt(now)
            .updatedAt(now)
            .build();
    return companyRepository.save(entity);
  }

  public Mono<Company> update(UUID id, Company company) {
    return companyRepository
        .findById(id)
        .switchIfEmpty(Mono.error(new IllegalArgumentException("Company not found: " + id)))
        .then(
            Mono.defer(() -> {
              Company updated =
                  Company.builder()
                      .id(id)
                      .name(company.getName())
                      .careersUrl(company.getCareersUrl())
                      .websiteUrl(company.getWebsiteUrl())
                      .description(company.getDescription())
                      .isActive(company.isActive())
                      .lastScanAt(company.getLastScanAt())
                      .scanStatus(company.getScanStatus())
                      .scanError(company.getScanError())
                      .createdAt(company.getCreatedAt())
                      .updatedAt(company.getUpdatedAt())
                      .build();
              // Builder-built entities are always marked as new; this one replaces an
              // existing row, so clear the flag and let save() issue an UPDATE by id.
              updated.setNew(false);
              return companyRepository.save(updated);
            }));
  }

  public Mono<Void> delete(UUID id) {
    return companyRepository
        .findById(id)
        .switchIfEmpty(Mono.error(new IllegalArgumentException("Company not found: " + id)))
        .then(companyRepository.deleteById(id));
  }
}
