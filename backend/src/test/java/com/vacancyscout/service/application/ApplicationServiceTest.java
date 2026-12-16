package com.vacancyscout.service.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.vacancyscout.config.DefaultUser;
import com.vacancyscout.dto.ApplicationView;
import com.vacancyscout.model.Application;
import com.vacancyscout.model.Vacancy;
import com.vacancyscout.repository.ApplicationHistoryRepository;
import com.vacancyscout.repository.ApplicationRepository;
import com.vacancyscout.repository.VacancyRepository;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

class ApplicationServiceTest {

  private ApplicationRepository applicationRepository;
  private ApplicationHistoryRepository applicationHistoryRepository;
  private VacancyRepository vacancyRepository;
  private ApplicationService service;

  @BeforeEach
  void setUp() {
    applicationRepository = mock(ApplicationRepository.class);
    applicationHistoryRepository = mock(ApplicationHistoryRepository.class);
    vacancyRepository = mock(VacancyRepository.class);
    service =
        new ApplicationService(
            applicationRepository, applicationHistoryRepository, vacancyRepository);
  }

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

  private Vacancy vacancy(UUID id) {
    return Vacancy.builder().id(id).title("Java Developer").companyName("Acme").build();
  }

  @Test
  void get_found_joinsVacancyDetails() {
    UUID vacancyId = UUID.randomUUID();
    Application application = application(vacancyId);
    when(applicationRepository.findByIdAndUserId(application.id(), DefaultUser.ID))
        .thenReturn(Mono.just(application));
    when(vacancyRepository.findById(vacancyId)).thenReturn(Mono.just(vacancy(vacancyId)));

    ApplicationView view = service.get(DefaultUser.ID, application.id()).block();

    assertThat(view).isNotNull();
    assertThat(view.vacancyTitle()).isEqualTo("Java Developer");
    assertThat(view.companyName()).isEqualTo("Acme");
    assertThat(view.status()).isEqualTo(Application.STATUS_DRAFT);
  }

  @Test
  void get_notFound_throws404() {
    UUID id = UUID.randomUUID();
    when(applicationRepository.findByIdAndUserId(eq(id), eq(DefaultUser.ID)))
        .thenReturn(Mono.empty());

    assertThrows(ResponseStatusException.class, () -> service.get(DefaultUser.ID, id).block());
  }

  @Test
  void markSent_updatesStatusAndReturnsView() {
    UUID vacancyId = UUID.randomUUID();
    Application application = application(vacancyId);
    when(applicationRepository.markSent(eq(application.id()), any())).thenReturn(Mono.just(true));
    Application sent =
        new Application(
            application.id(),
            DefaultUser.ID,
            vacancyId,
            Application.STATUS_SENT,
            application.coverLetter(),
            LocalDateTime.now(),
            application.createdAt(),
            LocalDateTime.now());
    when(applicationRepository.findByIdAndUserId(application.id(), DefaultUser.ID))
        .thenReturn(Mono.just(sent));
    when(vacancyRepository.findById(vacancyId)).thenReturn(Mono.just(vacancy(vacancyId)));

    ApplicationView view = service.markSent(DefaultUser.ID, application.id()).block();

    assertThat(view).isNotNull();
    assertThat(view.status()).isEqualTo(Application.STATUS_SENT);
    assertThat(view.sentAt()).isNotNull();
    verify(applicationRepository).markSent(eq(application.id()), any());
  }

  @Test
  void markSent_missingApplication_throws404() {
    UUID id = UUID.randomUUID();
    when(applicationRepository.markSent(eq(id), any())).thenReturn(Mono.just(false));

    assertThrows(ResponseStatusException.class, () -> service.markSent(DefaultUser.ID, id).block());
  }

  @Test
  void delete_existingApplication_removesHistoryAndApplication() {
    Application application = application(UUID.randomUUID());
    when(applicationRepository.findByIdAndUserId(application.id(), DefaultUser.ID))
        .thenReturn(Mono.just(application));
    when(applicationHistoryRepository.deleteByApplicationId(application.id()))
        .thenReturn(Mono.empty());
    when(applicationRepository.deleteByIdAndUserId(application.id(), DefaultUser.ID))
        .thenReturn(Mono.empty());

    service.delete(DefaultUser.ID, application.id()).block();

    verify(applicationHistoryRepository).deleteByApplicationId(application.id());
    verify(applicationRepository).deleteByIdAndUserId(application.id(), DefaultUser.ID);
  }

  @Test
  void delete_missingApplication_throws404() {
    UUID id = UUID.randomUUID();
    when(applicationRepository.findByIdAndUserId(eq(id), eq(DefaultUser.ID)))
        .thenReturn(Mono.empty());

    assertThrows(ResponseStatusException.class, () -> service.delete(DefaultUser.ID, id).block());
  }
}
