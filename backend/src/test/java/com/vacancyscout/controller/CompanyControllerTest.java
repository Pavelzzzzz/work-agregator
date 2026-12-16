package com.vacancyscout.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.vacancyscout.dto.SearchResponse;
import com.vacancyscout.model.Company;
import com.vacancyscout.service.company.CompanyService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@WebFluxTest(controllers = CompanyController.class)
public class CompanyControllerTest {
  @Autowired private WebTestClient webTestClient;

  @MockitoBean private CompanyService companyService;

  @Test
  void list_shouldReturnOk() {
    Mockito.when(companyService.list(anyInt(), anyInt()))
        .thenReturn(Mono.just(new SearchResponse<>(0L, List.of(), 0, 20)));
    webTestClient.get().uri("/api/companies").exchange().expectStatus().isOk();
  }

  @Test
  void list_shouldDefaultPagination() {
    Mockito.when(companyService.list(0, 20))
        .thenReturn(Mono.just(new SearchResponse<>(0L, List.of(), 0, 20)));
    webTestClient.get().uri("/api/companies").exchange().expectStatus().isOk();
    verify(companyService).list(0, 20);
  }

  @Test
  void list_shouldHonourPageParams() {
    Company company =
        Company.builder()
            .id(UUID.randomUUID())
            .name("Acme Corp")
            .careersUrl("https://acme.com/careers")
            .websiteUrl("https://acme.com")
            .description("A great company")
            .isActive(true)
            .build();
    Mockito.when(companyService.list(2, 10))
        .thenReturn(Mono.just(new SearchResponse<>(35L, List.of(company), 2, 10)));

    webTestClient
        .get()
        .uri(uriBuilder ->
            uriBuilder
                .path("/api/companies")
                .queryParam("page", 2)
                .queryParam("pageSize", 10)
                .build())
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.total")
        .isEqualTo(35)
        .jsonPath("$.page")
        .isEqualTo(2)
        .jsonPath("$.pageSize")
        .isEqualTo(10)
        .jsonPath("$.results.length()")
        .isEqualTo(1)
        .jsonPath("$.results[0].name")
        .isEqualTo("Acme Corp");
    verify(companyService).list(2, 10);
  }

  @Test
  void getById_found_returnsCompany() {
    UUID id = UUID.randomUUID();
    Company company =
        Company.builder()
            .id(id)
            .name("Acme Corp")
            .careersUrl("https://acme.com/careers")
            .websiteUrl("https://acme.com")
            .description("A great company")
            .isActive(true)
            .build();

    when(companyService.getById(id)).thenReturn(Mono.just(company));

    webTestClient
        .get()
        .uri("/api/companies/{id}", id)
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.id")
        .isEqualTo(id.toString())
        .jsonPath("$.name")
        .isEqualTo("Acme Corp")
        .jsonPath("$.careersUrl")
        .isEqualTo("https://acme.com/careers")
        .jsonPath("$.websiteUrl")
        .isEqualTo("https://acme.com")
        .jsonPath("$.description")
        .isEqualTo("A great company")
        .jsonPath("$.active")
        .isEqualTo(true);
  }

  @Test
  void getById_notFound_returns404() {
    UUID id = UUID.randomUUID();
    when(companyService.getById(id)).thenReturn(Mono.empty());

    webTestClient.get().uri("/api/companies/{id}", id).exchange().expectStatus().isNotFound();
  }

  @Test
  void getByName_found_returnsCompany() {
    when(companyService.getByName("Acme Corp"))
        .thenReturn(
            Mono.just(
                Company.builder().id(UUID.randomUUID()).name("Acme Corp").isActive(true).build()));

    webTestClient
        .get()
        .uri(uriBuilder ->
            uriBuilder.path("/api/companies/by-name").queryParam("name", "Acme Corp").build())
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.name")
        .isEqualTo("Acme Corp");
  }

  @Test
  void getByName_notFound_returns404() {
    when(companyService.getByName("Ghost Corp")).thenReturn(Mono.empty());

    webTestClient
        .get()
        .uri(uriBuilder ->
            uriBuilder.path("/api/companies/by-name").queryParam("name", "Ghost Corp").build())
        .exchange()
        .expectStatus()
        .isNotFound();
  }

  @Test
  void create_validBody_returnsSavedCompany() {
    UUID id = UUID.randomUUID();
    Company saved =
        Company.builder()
            .id(id)
            .name("New Corp")
            .careersUrl("https://new.com/careers")
            .websiteUrl("https://new.com")
            .description("New company")
            .isActive(true)
            .build();

    when(companyService.create(any(Company.class))).thenReturn(Mono.just(saved));

    Company request =
        Company.builder()
            .name("New Corp")
            .careersUrl("https://new.com/careers")
            .websiteUrl("https://new.com")
            .description("New company")
            .isActive(true)
            .build();

    webTestClient
        .post()
        .uri("/api/companies")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(request)
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.id")
        .isEqualTo(id.toString())
        .jsonPath("$.name")
        .isEqualTo("New Corp")
        .jsonPath("$.careersUrl")
        .isEqualTo("https://new.com/careers");
  }

  @Test
  void create_invalidBody_returns400() {
    webTestClient
        .post()
        .uri("/api/companies")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue("invalid json")
        .exchange()
        .expectStatus()
        .isBadRequest();
  }

  @Test
  void update_found_returnsOk() {
    UUID id = UUID.randomUUID();
    Company updated =
        Company.builder()
            .id(id)
            .name("Updated Corp")
            .careersUrl("https://updated.com/careers")
            .websiteUrl("https://updated.com")
            .description("Updated description")
            .isActive(true)
            .build();

    when(companyService.update(eq(id), any(Company.class))).thenReturn(Mono.just(updated));

    Company request =
        Company.builder()
            .name("Updated Corp")
            .careersUrl("https://updated.com/careers")
            .websiteUrl("https://updated.com")
            .description("Updated description")
            .isActive(true)
            .build();

    webTestClient
        .put()
        .uri("/api/companies/{id}", id)
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(request)
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.id")
        .isEqualTo(id.toString())
        .jsonPath("$.name")
        .isEqualTo("Updated Corp");
  }

  @Test
  void update_notFound_returnsEmptyBody() {
    UUID id = UUID.randomUUID();
    when(companyService.update(eq(id), any(Company.class))).thenReturn(Mono.empty());

    Company request =
        Company.builder().name("Ghost Corp").websiteUrl("https://ghost.com").isActive(true).build();

    webTestClient
        .put()
        .uri("/api/companies/{id}", id)
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(request)
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .isEmpty();
  }

  @Test
  void delete_found_returnsOk() {
    UUID id = UUID.randomUUID();
    when(companyService.delete(id)).thenReturn(Mono.empty());

    webTestClient.delete().uri("/api/companies/{id}", id).exchange().expectStatus().isOk();
  }

  @Test
  void delete_notFound_returnsOk() {
    UUID id = UUID.randomUUID();
    when(companyService.delete(id)).thenReturn(Mono.empty());

    webTestClient.delete().uri("/api/companies/{id}", id).exchange().expectStatus().isOk();
  }
}
