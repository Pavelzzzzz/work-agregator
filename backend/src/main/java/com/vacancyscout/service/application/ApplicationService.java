package com.vacancyscout.service.application;

import com.vacancyscout.dto.ApplicationView;
import com.vacancyscout.model.Application;
import com.vacancyscout.model.ApplicationHistory;
import com.vacancyscout.repository.ApplicationHistoryRepository;
import com.vacancyscout.repository.ApplicationRepository;
import com.vacancyscout.repository.VacancyRepository;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Lists applications, marks them sent and exposes cover-letter history. */
@Service
public class ApplicationService {

  private final ApplicationRepository applicationRepository;
  private final ApplicationHistoryRepository applicationHistoryRepository;
  private final VacancyRepository vacancyRepository;

  public ApplicationService(
      ApplicationRepository applicationRepository,
      ApplicationHistoryRepository applicationHistoryRepository,
      VacancyRepository vacancyRepository) {
    this.applicationRepository = applicationRepository;
    this.applicationHistoryRepository = applicationHistoryRepository;
    this.vacancyRepository = vacancyRepository;
  }

  public Flux<ApplicationView> list(UUID userId) {
    return applicationRepository.findByUserIdOrderByCreatedAtDesc(userId).flatMap(this::toView);
  }

  public Mono<ApplicationView> get(UUID userId, UUID id) {
    return applicationRepository
        .findByIdAndUserId(id, userId)
        .switchIfEmpty(
            Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found")))
        .flatMap(this::toView);
  }

  public Mono<ApplicationView> markSent(UUID userId, UUID id) {
    return applicationRepository
        .markSent(id, LocalDateTime.now())
        .flatMap(updated ->
            updated
                ? applicationRepository.findByIdAndUserId(id, userId)
                : Mono.<Application>empty())
        .switchIfEmpty(
            Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found")))
        .flatMap(this::toView);
  }

  public Flux<ApplicationHistory> history(UUID applicationId) {
    return applicationHistoryRepository.findByApplicationIdOrderByVersionDesc(applicationId);
  }

  /** Deletes the application together with its cover-letter history (no DB cascade). */
  public Mono<Void> delete(UUID userId, UUID id) {
    return applicationRepository
        .findByIdAndUserId(id, userId)
        .switchIfEmpty(
            Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found")))
        .flatMap(application ->
            applicationHistoryRepository
                .deleteByApplicationId(id)
                .then(applicationRepository.deleteByIdAndUserId(id, userId)));
  }

  private Mono<ApplicationView> toView(Application application) {
    return vacancyRepository
        .findById(application.vacancyId())
        .map(vacancy ->
            ApplicationView.of(application, vacancy.title(), vacancy.companyName(), vacancy.url()))
        .defaultIfEmpty(ApplicationView.of(application, null, null, null));
  }
}
