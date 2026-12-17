package com.vacancyscout.service.company;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.vacancyscout.exception.EntityNotFoundException;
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
    when(companyRepository.countByIsActiveTrue()).thenReturn(Mono.just(1L));
    when(companyRepository.findAllByIsActiveTrue(any(Pageable.class))).thenReturn(Flux.just(c));

    var response = service.list(0, 20).block();

    assertThat(response).isNotNull();
    assertThat(response.total()).isEqualTo(1L);
    assertThat(response.results()).hasSize(1);
    assertThat(response.page()).isEqualTo(0);
    assertThat(response.pageSize()).isEqualTo(20);

    ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
    verify(companyRepository).findAllByIsActiveTrue(pageableCaptor.capture());
    Pageable pageable = pageableCaptor.getValue();
    assertThat(pageable.getOffset()).isZero();
    assertThat(pageable.getPageSize()).isEqualTo(20);
    assertThat(pageable.getSort().toString()).contains("name");
  }

  @Test
  void list_shouldApplyOffsetForLaterPages() {
    when(companyRepository.countByIsActiveTrue()).thenReturn(Mono.just(35L));
    when(companyRepository.findAllByIsActiveTrue(any(Pageable.class))).thenReturn(Flux.empty());

    var response = service.list(2, 10).block();

    assertThat(response).isNotNull();
    assertThat(response.total()).isEqualTo(35L);
    assertThat(response.results()).isEmpty();
    assertThat(response.page()).isEqualTo(2);
    assertThat(response.pageSize()).isEqualTo(10);

    ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
    verify(companyRepository).findAllByIsActiveTrue(pageableCaptor.capture());
    assertThat(pageableCaptor.getValue().getOffset()).isEqualTo(20L);
  }

  @Test
  void getByName_shouldReturnFirstRowWhenDuplicatesExist() {
    Company first = Company.builder().id(UUID.randomUUID()).name("ACME").isActive(true).build();
    Company second = Company.builder().id(UUID.randomUUID()).name("ACME").isActive(true).build();
    when(companyRepository.findByName("ACME")).thenReturn(Flux.just(first, second));

    var result = service.getByName("ACME").block();

    assertThat(result).isNotNull();
    assertThat(result.getId()).isEqualTo(first.getId());
  }

  @Test
  void getByName_shouldReturnEmptyWhenMissing() {
    when(companyRepository.findByName("GHOST")).thenReturn(Flux.empty());

    assertThat(service.getByName("GHOST").block()).isNull();
  }

  @Test
  void update_shouldRewriteMutableFields() {
    UUID id = UUID.randomUUID();
    Company existing =
        Company.builder().id(id).name("Old").scanStatus("ACTIVE").isActive(true).build();
    Company request =
        Company.builder()
            .name("New")
            .careersUrl("https://new.example.com")
            .description("new description")
            .isActive(false)
            .build();
    when(companyRepository.findById(id)).thenReturn(Mono.just(existing));
    when(companyRepository.update(any(Company.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

    Company result = service.update(id, request).block();

    assertThat(result).isNotNull();
    assertThat(result.id()).isEqualTo(id);
    assertThat(result.name()).isEqualTo("New");
    assertThat(result.careersUrl()).isEqualTo("https://new.example.com");
    assertThat(result.description()).isEqualTo("new description");
    assertThat(result.isActive()).isFalse();
    ArgumentCaptor<Company> captor = ArgumentCaptor.forClass(Company.class);
    verify(companyRepository).update(captor.capture());
    assertThat(captor.getValue().id()).isEqualTo(id);
  }

  @Test
  void update_shouldFailWithNotFoundWhenMissing() {
    UUID id = UUID.randomUUID();
    when(companyRepository.findById(id)).thenReturn(Mono.empty());

    Company request = Company.builder().name("Ghost").isActive(true).build();

    assertThatThrownBy(() -> service.update(id, request).block())
        .isInstanceOf(EntityNotFoundException.class)
        .hasMessageContaining(id.toString());
  }

  @Test
  void delete_shouldFailWithNotFoundWhenMissing() {
    UUID id = UUID.randomUUID();
    when(companyRepository.findById(id)).thenReturn(Mono.empty());

    assertThatThrownBy(() -> service.delete(id).block())
        .isInstanceOf(EntityNotFoundException.class)
        .hasMessageContaining(id.toString());
  }
}
