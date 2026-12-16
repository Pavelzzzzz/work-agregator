package com.vacancyscout.service.ai;

import com.vacancyscout.config.DefaultUser;
import com.vacancyscout.model.Application;
import com.vacancyscout.model.ApplicationHistory;
import com.vacancyscout.model.Resume;
import com.vacancyscout.model.Vacancy;
import com.vacancyscout.repository.ApplicationHistoryRepository;
import com.vacancyscout.repository.ApplicationRepository;
import com.vacancyscout.repository.ResumeRepository;
import com.vacancyscout.repository.VacancyRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

/**
 * Generates cover letters with the local LM Studio model and keeps one application row per (user,
 * vacancy); regenerating a letter appends a new version to application_history.
 */
@Service
public class CoverLetterService {

  private static final String SYSTEM_PROMPT =
      """
      You are an expert career coach writing cover letters for job applications.
      Write a concise, professional cover letter of 250-400 words in the same language
      as the job posting. Structure: greeting, an opening hook, two or three paragraphs
      that map the candidate's concrete experience to the role's requirements, and a
      closing call to action. Never invent facts that are not in the resume, never use
      placeholders such as [Your Name], and return only the cover letter text without
      markdown, quotes or commentary.
      """;

  private static final int MAX_RESUME_CHARS = 8000;

  private final LmStudioClient lmStudioClient;
  private final VacancyRepository vacancyRepository;
  private final ResumeRepository resumeRepository;
  private final ApplicationRepository applicationRepository;
  private final ApplicationHistoryRepository applicationHistoryRepository;

  public CoverLetterService(
      LmStudioClient lmStudioClient,
      VacancyRepository vacancyRepository,
      ResumeRepository resumeRepository,
      ApplicationRepository applicationRepository,
      ApplicationHistoryRepository applicationHistoryRepository) {
    this.lmStudioClient = lmStudioClient;
    this.vacancyRepository = vacancyRepository;
    this.resumeRepository = resumeRepository;
    this.applicationRepository = applicationRepository;
    this.applicationHistoryRepository = applicationHistoryRepository;
  }

  /** Generates (or regenerates) the cover letter for one vacancy using the given resume. */
  public Mono<Application> generate(UUID vacancyId, UUID resumeId) {
    return Mono.zip(
            vacancyRepository
                .findById(vacancyId)
                .switchIfEmpty(
                    Mono.error(
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Vacancy not found"))),
            resumeRepository
                .findByIdAndUserId(resumeId, DefaultUser.ID)
                .switchIfEmpty(
                    Mono.error(
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found"))))
        .flatMap(tuple ->
            lmStudioClient.complete(SYSTEM_PROMPT, buildUserPrompt(tuple.getT1(), tuple.getT2())))
        .flatMap(letter ->
            applicationRepository
                .findFirstByUserIdAndVacancyIdOrderByCreatedAtDesc(DefaultUser.ID, vacancyId)
                .flatMap(existing -> applyRegeneration(existing, letter))
                .switchIfEmpty(Mono.defer(() -> createApplication(vacancyId, letter))));
  }

  private Mono<Application> createApplication(UUID vacancyId, String letter) {
    LocalDateTime now = LocalDateTime.now();
    Application application =
        new Application(
            UUID.randomUUID(),
            DefaultUser.ID,
            vacancyId,
            Application.STATUS_DRAFT,
            letter,
            null,
            now,
            now);
    return applicationRepository
        .save(application)
        .flatMap(saved -> appendHistory(saved.id(), letter, 1).thenReturn(saved));
  }

  private Mono<Application> applyRegeneration(Application existing, String letter) {
    return applicationHistoryRepository
        .findFirstByApplicationIdOrderByVersionDesc(existing.id())
        .map(CoverLetterService::nextVersion)
        .defaultIfEmpty(1)
        .flatMap(version ->
            applicationRepository
                .updateCoverLetter(existing.id(), letter)
                .then(appendHistory(existing.id(), letter, version)))
        .then(applicationRepository.findByIdAndUserId(existing.id(), DefaultUser.ID))
        .defaultIfEmpty(existing);
  }

  private static int nextVersion(ApplicationHistory latest) {
    return latest.version() == null ? 1 : latest.version() + 1;
  }

  private Mono<ApplicationHistory> appendHistory(UUID applicationId, String letter, int version) {
    return applicationHistoryRepository.save(
        new ApplicationHistory(
            UUID.randomUUID(), applicationId, letter, version, LocalDateTime.now()));
  }

  private static String buildUserPrompt(Vacancy vacancy, Resume resume) {
    List<String> lines = new ArrayList<>();
    lines.add("JOB POSTING");
    lines.add("Title: " + nullToEmpty(vacancy.title()));
    lines.add("Company: " + nullToEmpty(vacancy.companyName()));
    if (vacancy.location() != null && !vacancy.location().isBlank()) {
      lines.add("Location: " + vacancy.location());
    }
    if (vacancy.salaryMin() != null || vacancy.salaryMax() != null) {
      lines.add(
          "Salary: "
              + (vacancy.salaryMin() == null ? "" : vacancy.salaryMin())
              + " - "
              + (vacancy.salaryMax() == null ? "" : vacancy.salaryMax())
              + " "
              + nullToEmpty(vacancy.salaryCurrency()));
    }
    addSection(lines, "Description", vacancy.description());
    addSection(lines, "Requirements", vacancy.requirements());
    addSection(lines, "Responsibilities", vacancy.responsibilities());
    lines.add("");
    lines.add("CANDIDATE RESUME");
    lines.add(truncate(resume.content(), MAX_RESUME_CHARS));
    return String.join("\n", lines);
  }

  private static void addSection(List<String> lines, String label, String value) {
    if (value != null && !value.isBlank()) {
      lines.add(label + ":\n" + value.strip());
    }
  }

  private static String truncate(String value, int maxChars) {
    String text = nullToEmpty(value).strip();
    return text.length() <= maxChars ? text : text.substring(0, maxChars) + "...";
  }

  private static String nullToEmpty(String value) {
    return value == null ? "" : value;
  }
}
