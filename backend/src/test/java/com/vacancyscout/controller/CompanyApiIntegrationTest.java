package com.vacancyscout.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.vacancyscout.AbstractIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** End-to-end checks for company CRUD over HTTP (real PostgreSQL via Testcontainers). */
@Tag("integration")
class CompanyApiIntegrationTest extends AbstractIntegrationTest {

  private static final JsonMapper MAPPER = JsonMapper.builder().build();

  @LocalServerPort private int port;

  private WebTestClient webTestClient;

  private static final String COMPANY_JSON =
      """
      {"name":"__it-company__","careersUrl":"https://example.com/careers",
       "websiteUrl":"https://example.com","description":"integration test company",
       "active":true}
      """;

  @Autowired
  void initClient() {
    webTestClient = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
  }

  @Test
  void createListGetUpdateDeleteCompany() throws Exception {
    // Create
    byte[] created =
        webTestClient
            .post()
            .uri("/api/companies")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(COMPANY_JSON)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBody();
    assertThat(created).isNotNull();
    JsonNode node = MAPPER.readTree(created);
    String id = node.path("id").asText();
    assertThat(id).isNotBlank();
    UUID.fromString(id);

    // List contains the new company
    webTestClient
        .get()
        .uri("/api/companies?page=0&pageSize=500")
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.total")
        .isEqualTo(1)
        .jsonPath("$.results[0].name")
        .isEqualTo("__it-company__");

    // Get by id
    webTestClient
        .get()
        .uri("/api/companies/" + id)
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.name")
        .isEqualTo("__it-company__");

    // Update
    String updatedJson =
        COMPANY_JSON.replace(
            "\"description\":\"integration test company\"",
            "\"description\":\"updated description\"");
    webTestClient
        .put()
        .uri("/api/companies/" + id)
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(updatedJson)
        .exchange()
        .expectStatus()
        .isOk();

    // Delete
    webTestClient.delete().uri("/api/companies/" + id).exchange().expectStatus().isOk();

    // Gone
    webTestClient.get().uri("/api/companies/" + id).exchange().expectStatus().isNotFound();

    // Update and delete of a missing company are mapped to 404 by the global handler.
    String missing = UUID.randomUUID().toString();
    webTestClient
        .put()
        .uri("/api/companies/" + missing)
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(updatedJson)
        .exchange()
        .expectStatus()
        .isNotFound();
    webTestClient.delete().uri("/api/companies/" + missing).exchange().expectStatus().isNotFound();
  }
}
