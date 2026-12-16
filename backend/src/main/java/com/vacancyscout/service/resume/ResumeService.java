package com.vacancyscout.service.resume;

import com.vacancyscout.config.DefaultUser;
import com.vacancyscout.model.Resume;
import com.vacancyscout.repository.ResumeRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Stores uploaded resumes: extracts PDF text into {@code content} and keeps the raw file on disk.
 */
@Service
public class ResumeService {

  private final ResumeRepository resumeRepository;
  private final PdfTextExtractor pdfTextExtractor;
  private final String storageDir;

  public ResumeService(
      ResumeRepository resumeRepository,
      PdfTextExtractor pdfTextExtractor,
      @Value("${resume.storage-dir:./data/resumes}") String storageDir) {
    this.resumeRepository = resumeRepository;
    this.pdfTextExtractor = pdfTextExtractor;
    this.storageDir = storageDir;
  }

  public Mono<Resume> upload(String fileName, byte[] pdfBytes) {
    String text = pdfTextExtractor.extract(pdfBytes);
    return storeFile(fileName, pdfBytes)
        .map(path -> buildResume(fileName, path, text))
        .flatMap(resumeRepository::save);
  }

  public Flux<Resume> list() {
    return resumeRepository.findByUserIdOrderByCreatedAtDesc(DefaultUser.ID);
  }

  public Mono<Resume> get(UUID id) {
    return resumeRepository.findByIdAndUserId(id, DefaultUser.ID);
  }

  public Mono<Void> delete(UUID id) {
    return resumeRepository.deleteByIdAndUserId(id, DefaultUser.ID);
  }

  private Mono<String> storeFile(String fileName, byte[] pdfBytes) {
    return Mono.fromCallable(() -> {
      Path dir = Paths.get(storageDir);
      Files.createDirectories(dir);
      Path target = dir.resolve(uniqueFileName(fileName));
      Files.write(target, pdfBytes);
      return target.toAbsolutePath().toString();
    });
  }

  private static Resume buildResume(String fileName, String path, String text) {
    LocalDateTime now = LocalDateTime.now();
    return new Resume(
        UUID.randomUUID(), DefaultUser.ID, sanitizeFileName(fileName), path, text, now, now);
  }

  private static String uniqueFileName(String fileName) {
    return UUID.randomUUID() + sanitizeFileName(fileName);
  }

  /** Strips directory components and anything unsafe so the name cannot escape the storage dir. */
  private static String sanitizeFileName(String fileName) {
    if (fileName == null || fileName.isBlank()) {
      return "resume.pdf";
    }
    String base = Paths.get(fileName).getFileName().toString();
    String cleaned = base.replaceAll("[^a-zA-Z0-9._-]", "_");
    return cleaned.isBlank() ? "resume.pdf" : cleaned;
  }
}
