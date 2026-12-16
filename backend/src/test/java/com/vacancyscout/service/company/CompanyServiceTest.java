package com.vacancyscout.service.company;

import static org.assertj.core.api.Assertions.assertThat;

import com.vacancyscout.model.Company;
import com.vacancyscout.repository.CompanyRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.data.domain.Pageable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public class CompanyServiceTest {
  private final CompanyRepository companyRepository = Mockito.mock(CompanyRepository.class);
  private final CompanyService service = new CompanyService(companyRepository);

  @Test
  void list_shouldReturnPagedActiveCompanies() {
    Company c = Company.builder().id(UUID.randomUUID()).name("ACME").isActive(true).build();
    Mockito.when(companyRepository.countByIsActiveTrue()).thenReturn(Mono.just(1L));
    Mockito.when(companyRepository.findAllByIsActiveTrue(Mockito.any(Pageable.class)))
        .thenReturn(Flux.just(c));

    var response = service.list(0, 20).block();

    assertThat(response).isNotNull();
    assertThat(response.total()).isEqualTo(1L);
    assertThat(response.results()).hasSize(1);
    assertThat(response.page()).isEqualTo(0);
    assertThat(response.pageSize()).isEqualTo(20);

    ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
    Mockito.verify(companyRepository).findAllByIsActiveTrue(pageableCaptor.capture());
    Pageable pageable = pageableCaptor.getValue();
    assertThat(pageable.getOffset()).isZero();
    assertThat(pageable.getPageSize()).isEqualTo(20);
    assertThat(pageable.getSort().toString()).contains("name");
  }

  @Test
  void list_shouldApplyOffsetForLaterPages() {
    Mockito.when(companyRepository.countByIsActiveTrue()).thenReturn(Mono.just(35L));
    Mockito.when(companyRepository.findAllByIsActiveTrue(Mockito.any(Pageable.class)))
        .thenReturn(Flux.empty());

    var response = service.list(2, 10).block();

    assertThat(response).isNotNull();
    assertThat(response.total()).isEqualTo(35L);
    assertThat(response.results()).isEmpty();
    assertThat(response.page()).isEqualTo(2);
    assertThat(response.pageSize()).isEqualTo(10);

    ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
    Mockito.verify(companyRepository).findAllByIsActiveTrue(pageableCaptor.capture());
    assertThat(pageableCaptor.getValue().getOffset()).isEqualTo(20L);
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
