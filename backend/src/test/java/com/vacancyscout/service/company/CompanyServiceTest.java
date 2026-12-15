package com.vacancyscout.service.company;

import static org.assertj.core.api.Assertions.assertThat;

import com.vacancyscout.model.Company;
import com.vacancyscout.repository.CompanyRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import reactor.core.publisher.Flux;

public class CompanyServiceTest {
  private final CompanyRepository companyRepository = Mockito.mock(CompanyRepository.class);
  private final CompanyService service = new CompanyService(companyRepository);

  @Test
  void listAll_shouldReturnActiveCompanies() {
    Company c = Company.builder().id(UUID.randomUUID()).name("ACME").isActive(true).build();
    Mockito.when(companyRepository.findAllByIsActiveTrue()).thenReturn(Flux.just(c));
    var result = service.listAll().collectList().block();
    assertThat(result).isNotNull();
    assertThat(result).hasSizeGreaterThan(0);
  }

  @Test
  void getByName_shouldReturnFirstRowWhenDuplicatesExist() {
    Company first = Company.builder().id(UUID.randomUUID()).name("ACME").isActive(true).build();
    Company second = Company.builder().id(UUID.randomUUID()).name("ACME").isActive(true).build();
    Mockito.when(companyRepository.findByName("ACME")).thenReturn(Flux.just(first, second));

    var result = service.getByName("ACME").block();

    assertThat(result).isNotNull();
    assertThat(result.getId()).isEqualTo(first.getId());
  }

  @Test
  void getByName_shouldReturnEmptyWhenMissing() {
    Mockito.when(companyRepository.findByName("GHOST")).thenReturn(Flux.empty());

    assertThat(service.getByName("GHOST").block()).isNull();
  }
}
