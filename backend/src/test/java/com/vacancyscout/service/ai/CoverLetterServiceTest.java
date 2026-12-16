package com.vacancyscout.service.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.vacancyscout.config.DefaultUser;
import com.vacancyscout.model.Application;
import com.vacancyscout.model.ApplicationHistory;
import com.vacancyscout.model.Resume;
import com.vacancyscout.model.Vacancy;
import com.vacancyscout.repository.ApplicationHistoryRepository;
import com.vacancyscout.repository.ApplicationRepository;
import com.vacancyscout.repository.ResumeRepository;
import com.vacancyscout.repository.VacancyRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

class CoverLetterServiceTest {

  private LmStudioClient lmStudioClient;
  private VacancyRepository vacancyRepository;
  private ResumeRepository resumeRepository;
  private ApplicationRepository applicationRepository;
  private ApplicationHistoryRepository historyRepository;
  private CoverLetterService service;

  @BeforeEach
  void setUp() {
    lmStudioClient = mock(LmStudioClient.class);
    vacancyRepository = mock(VacancyRepository.class);
    resumeRepository = mock(ResumeRepository.class);
    applicationRepository = mock(ApplicationRepository.class);
    historyRepository = mock(ApplicationHistoryRepository.class);
    service =
        new CoverLetterService(
            lmStudioClient,
            vacancyRepository,
            resumeRepository,
            applicationRepository,
            historyRepository);
  }

  private Vacancy vacancy() {
    return Vacancy.builder()
        .id(UUID.randomUUID())
        .title("Java Developer")
        .companyName("Acme Corp")
        .location("Minsk")
        .salaryMin(new BigDecimal("1000"))
        .salaryMax(new BigDecimal("2000"))
        .salaryCurrency("BYN")
        .description("We hire Java devs")
        .requirements("Java 21")
        .responsibilities("Write code")
        .build();
  }

  private Resume resume() {
    LocalDateTime now = LocalDateTime.now();
    return new Resume(
        UUID.randomUUID(),
        DefaultUser.ID,
        "cv.pdf",
        "/tmp/cv.pdf",
        "Java developer with 5y exp",
        now,
        now);
  }

  @Test
  void generate_newApplication_savesAndAppendsHistory() {
    Vacancy vacancy = vacancy();
    Resume resume = resume();
    when(vacancyRepository.findById(vacancy.id())).thenReturn(Mono.just(vacancy));
    when(resumeRepository.findByIdAndUserId(resume.id(), DefaultUser.ID))
        .thenReturn(Mono.just(resume));
    when(lmStudioClient.complete(anyString(), anyString()))
        .thenReturn(Mono.just("Dear hiring manager, ..."));
    when(applicationRepository.findFirstByUserIdAndVacancyIdOrderByCreatedAtDesc(
            DefaultUser.ID, vacancy.id()))
        .thenReturn(Mono.empty());
    when(applicationRepository.save(any(Application.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
    when(historyRepository.save(any(ApplicationHistory.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

    Application result = service.generate(vacancy.id(), resume.id()).block();

    assertThat(result).isNotNull();
    assertThat(result.status()).isEqualTo(Application.STATUS_DRAFT);
    assertThat(result.coverLetter()).isEqualTo("Dear hiring manager, ...");
    verify(applicationRepository).save(any(Application.class));
    verify(historyRepository).save(any(ApplicationHistory.class));
  }

  @Test
  void generate_promptContainsVacancyAndResumeData() {
    Vacancy vacancy = vacancy();
    Resume resume = resume();
    when(vacancyRepository.findById(vacancy.id())).thenReturn(Mono.just(vacancy));
    when(resumeRepository.findByIdAndUserId(resume.id(), DefaultUser.ID))
        .thenReturn(Mono.just(resume));
    when(lmStudioClient.complete(anyString(), anyString())).thenReturn(Mono.just("letter"));
    when(applicationRepository.findFirstByUserIdAndVacancyIdOrderByCreatedAtDesc(
            DefaultUser.ID, vacancy.id()))
        .thenReturn(Mono.empty());
    when(applicationRepository.save(any(Application.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
    when(historyRepository.save(any(ApplicationHistory.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

    service.generate(vacancy.id(), resume.id()).block();

    verify(lmStudioClient).complete(anyString(), contains("Java 21"));
    verify(lmStudioClient).complete(anyString(), contains("5y exp"));
  }

  @Test
  void generate_vacancyNotFound_failsWith404() {
    UUID vacancyId = UUID.randomUUID();
    when(vacancyRepository.findById(vacancyId)).thenReturn(Mono.empty());
    when(resumeRepository.findByIdAndUserId(any(), eq(DefaultUser.ID))).thenReturn(Mono.empty());

    assertThrows(
        ResponseStatusException.class,
        () -> service.generate(vacancyId, UUID.randomUUID()).block());
  }

  @Test
  void generate_resumeNotFound_failsWith404() {
    Vacancy vacancy = vacancy();
    when(vacancyRepository.findById(vacancy.id())).thenReturn(Mono.just(vacancy));
    when(resumeRepository.findByIdAndUserId(any(), eq(DefaultUser.ID))).thenReturn(Mono.empty());

    assertThrows(
        ResponseStatusException.class,
        () -> service.generate(vacancy.id(), UUID.randomUUID()).block());
  }

  @Test
  void generate_regeneratesExistingApplication_withNewHistoryVersion() {
    Vacancy vacancy = vacancy();
    Resume resume = resume();
    Application existing =
        new Application(
            UUID.randomUUID(),
            DefaultUser.ID,
            vacancy.id(),
            Application.STATUS_SENT,
            "old letter",
            LocalDateTime.now(),
            LocalDateTime.now(),
            LocalDateTime.now());
    ApplicationHistory latest =
        new ApplicationHistory(
            UUID.randomUUID(), existing.id(), "old letter", 3, LocalDateTime.now());

    when(vacancyRepository.findById(vacancy.id())).thenReturn(Mono.just(vacancy));
    when(resumeRepository.findByIdAndUserId(resume.id(), DefaultUser.ID))
        .thenReturn(Mono.just(resume));
    when(lmStudioClient.complete(anyString(), anyString())).thenReturn(Mono.just("new letter"));
    when(applicationRepository.findFirstByUserIdAndVacancyIdOrderByCreatedAtDesc(
            DefaultUser.ID, vacancy.id()))
        .thenReturn(Mono.just(existing));
    when(historyRepository.findFirstByApplicationIdOrderByVersionDesc(existing.id()))
        .thenReturn(Mono.just(latest));
    when(applicationRepository.updateCoverLetter(existing.id(), "new letter"))
        .thenReturn(Mono.just(true));
    when(historyRepository.save(any(ApplicationHistory.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
    when(applicationRepository.findByIdAndUserId(existing.id(), DefaultUser.ID))
        .thenReturn(Mono.just(existing));

    Application result = service.generate(vacancy.id(), resume.id()).block();

    assertThat(result).isNotNull();
    verify(applicationRepository).updateCoverLetter(existing.id(), "new letter");
    verify(applicationRepository, never()).save(any(Application.class));
    verify(historyRepository).save(any(ApplicationHistory.class));
  }
}
