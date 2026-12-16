package com.vacancyscout.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.vacancyscout.config.DefaultUser;
import com.vacancyscout.dto.ApplicationView;
import com.vacancyscout.dto.GenerateApplicationRequest;
import com.vacancyscout.model.Application;
import com.vacancyscout.service.ai.AiGenerationException;
import com.vacancyscout.service.ai.CoverLetterService;
import com.vacancyscout.service.application.ApplicationService;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@WebFluxTest(controllers = ApplicationController.class)
public class ApplicationControllerTest {
  @Autowired private WebTestClient webTestClient;

  @MockitoBean private CoverLetterService coverLetterService;
  @MockitoBean private ApplicationService applicationService;

  private Application application(UUID vacancyId) {
    LocalDateTime now = LocalDateTime.now();
    return new Application(
        UUID.randomUUID(),
        DefaultUser.ID,
        vacancyId,
        Application.STATUS_DRAFT,
        "Dear hiring manager, ...",
        null,
        now,
        now);
  }

  @Test
  void generate_validBody_returnsApplicationView() {
    UUID vacancyId = UUID.randomUUID();
    Application application = application(vacancyId);
    when(coverLetterService.generate(eq(vacancyId), any())).thenReturn(Mono.just(application));

    webTestClient
        .post()
        .uri("/api/applications/generate")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(new GenerateApplicationRequest(vacancyId, UUID.randomUUID()))
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.vacancyId")
        .isEqualTo(vacancyId.toString())
        .jsonPath("$.status")
        .isEqualTo("DRAFT");
  }

  @Test
  void generate_missingVacancyId_returns400() {
    webTestClient
        .post()
        .uri("/api/applications/generate")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(new GenerateApplicationRequest(null, UUID.randomUUID()))
        .exchange()
        .expectStatus()
        .isBadRequest();
  }

  @Test
  void generate_aiFailure_returns502() {
    when(coverLetterService.generate(any(), any()))
        .thenReturn(Mono.error(new AiGenerationException("LM Studio is down")));

    webTestClient
        .post()
        .uri("/api/applications/generate")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(new GenerateApplicationRequest(UUID.randomUUID(), UUID.randomUUID()))
        .exchange()
        .expectStatus()
        .is5xxServerError();
  }

  @Test
  void list_returnsApplications() {
    when(applicationService.list(DefaultUser.ID)).thenReturn(Flux.empty());

    webTestClient.get().uri("/api/applications").exchange().expectStatus().isOk();
  }

  @Test
  void markSent_returnsUpdatedApplication() {
    UUID id = UUID.randomUUID();
    Application sent =
        new Application(
            id,
            DefaultUser.ID,
            UUID.randomUUID(),
            Application.STATUS_SENT,
            "letter",
            LocalDateTime.now(),
            LocalDateTime.now(),
            LocalDateTime.now());
    ApplicationView view = ApplicationView.of(sent, null, null, null);
    when(applicationService.markSent(DefaultUser.ID, id)).thenReturn(Mono.just(view));

    webTestClient
        .post()
        .uri("/api/applications/{id}/sent", id)
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.status")
        .isEqualTo("SENT");
  }

  @Test
  void delete_existingApplication_returns204OrEmpty() {
    UUID id = UUID.randomUUID();
    when(applicationService.delete(DefaultUser.ID, id)).thenReturn(Mono.empty());

    webTestClient
        .delete()
        .uri("/api/applications/{id}", id)
        .exchange()
        .expectStatus()
        .is2xxSuccessful();

    verify(applicationService).delete(DefaultUser.ID, id);
  }

  @Test
  void delete_missingApplication_returns404() {
    UUID id = UUID.randomUUID();
    when(applicationService.delete(DefaultUser.ID, id))
        .thenReturn(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND)));

    webTestClient.delete().uri("/api/applications/{id}", id).exchange().expectStatus().isNotFound();
  }
}
