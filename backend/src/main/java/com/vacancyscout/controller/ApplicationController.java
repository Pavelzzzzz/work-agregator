package com.vacancyscout.controller;

import com.vacancyscout.config.DefaultUser;
import com.vacancyscout.dto.ApplicationView;
import com.vacancyscout.dto.GenerateApplicationRequest;
import com.vacancyscout.model.ApplicationHistory;
import com.vacancyscout.service.ai.AiGenerationException;
import com.vacancyscout.service.ai.CoverLetterService;
import com.vacancyscout.service.application.ApplicationService;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Application tracking: AI cover-letter generation, status and history. */
@RestController
@RequestMapping("/api/applications")
public class ApplicationController {

  private final CoverLetterService coverLetterService;
  private final ApplicationService applicationService;

  public ApplicationController(
      CoverLetterService coverLetterService, ApplicationService applicationService) {
    this.coverLetterService = coverLetterService;
    this.applicationService = applicationService;
  }

  @PostMapping("/generate")
  public Mono<ApplicationView> generate(@RequestBody GenerateApplicationRequest request) {
    if (request == null || request.vacancyId() == null || request.resumeId() == null) {
      return Mono.error(
          new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "vacancyId and resumeId are required"));
    }
    return coverLetterService
        .generate(request.vacancyId(), request.resumeId())
        .map(application -> ApplicationView.of(application, null, null, null))
        .onErrorMap(
            AiGenerationException.class,
            e ->
                new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "Cover letter generation failed: " + e.getMessage()));
  }

  @GetMapping
  public Flux<ApplicationView> list() {
    return applicationService.list(DefaultUser.ID);
  }

  @GetMapping("/{id}")
  public Mono<ApplicationView> get(@PathVariable UUID id) {
    return applicationService.get(DefaultUser.ID, id);
  }

  @PostMapping("/{id}/sent")
  public Mono<ApplicationView> markSent(@PathVariable UUID id) {
    return applicationService.markSent(DefaultUser.ID, id);
  }

  @GetMapping("/{id}/history")
  public Flux<ApplicationHistory> history(@PathVariable UUID id) {
    return applicationService.history(id);
  }

  @DeleteMapping("/{id}")
  public Mono<Void> delete(@PathVariable UUID id) {
    return applicationService.delete(DefaultUser.ID, id);
  }
}
