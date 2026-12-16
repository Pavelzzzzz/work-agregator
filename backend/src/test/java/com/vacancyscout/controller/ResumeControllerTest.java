package com.vacancyscout.controller;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.vacancyscout.config.DefaultUser;
import com.vacancyscout.model.Resume;
import com.vacancyscout.service.resume.ResumeService;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@WebFluxTest(controllers = ResumeController.class)
public class ResumeControllerTest {
  @Autowired private WebTestClient webTestClient;

  @MockitoBean private ResumeService resumeService;

  private Resume resume() {
    LocalDateTime now = LocalDateTime.now();
    return new Resume(
        UUID.randomUUID(), DefaultUser.ID, "cv.pdf", "/data/cv.pdf", "text", now, now);
  }

  @Test
  void upload_validMultipart_returnsResume() {
    when(resumeService.upload(any(), any())).thenReturn(Mono.just(resume()));

    MultipartBodyBuilder builder = new MultipartBodyBuilder();
    builder.part("file", new ByteArrayResource("%PDF-1.4 fake".getBytes(UTF_8))).filename("cv.pdf");

    webTestClient
        .post()
        .uri("/api/resumes")
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(BodyInserters.fromMultipartData(builder.build()))
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.fileName")
        .isEqualTo("cv.pdf");
  }

  @Test
  void list_returnsResumes() {
    when(resumeService.list()).thenReturn(Flux.empty());

    webTestClient.get().uri("/api/resumes").exchange().expectStatus().isOk();
  }

  @Test
  void get_notFound_returns404() {
    when(resumeService.get(any())).thenReturn(Mono.empty());

    webTestClient
        .get()
        .uri("/api/resumes/{id}", UUID.randomUUID())
        .exchange()
        .expectStatus()
        .isNotFound();
  }

  @Test
  void delete_returnsOk() {
    when(resumeService.delete(any())).thenReturn(Mono.empty());

    webTestClient
        .delete()
        .uri("/api/resumes/{id}", UUID.randomUUID())
        .exchange()
        .expectStatus()
        .isOk();
  }
}
