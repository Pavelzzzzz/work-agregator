package com.vacancyscout.controller;

import com.vacancyscout.model.Resume;
import com.vacancyscout.service.resume.PdfParseException;
import com.vacancyscout.service.resume.ResumeService;
import java.util.UUID;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Upload and inspection of resume files (PDF). */
@RestController
@RequestMapping("/api/resumes")
public class ResumeController {

  private final ResumeService resumeService;

  public ResumeController(ResumeService resumeService) {
    this.resumeService = resumeService;
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public Mono<Resume> upload(@RequestPart("file") Mono<FilePart> filePart) {
    return filePart
        .flatMap(part ->
            DataBufferUtils.join(part.content())
                .map(ResumeController::toByteArray)
                .flatMap(bytes -> resumeService.upload(part.filename(), bytes)))
        .switchIfEmpty(
            Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "No file part 'file'")))
        .onErrorMap(
            PdfParseException.class,
            e -> new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage()));
  }

  @GetMapping
  public Flux<Resume> list() {
    return resumeService.list();
  }

  @GetMapping("/{id}")
  public Mono<Resume> get(@PathVariable UUID id) {
    return resumeService
        .get(id)
        .switchIfEmpty(
            Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Resume not found")));
  }

  @DeleteMapping("/{id}")
  public Mono<Void> delete(@PathVariable UUID id) {
    return resumeService.delete(id);
  }

  private static byte[] toByteArray(DataBuffer buffer) {
    byte[] bytes = new byte[buffer.readableByteCount()];
    buffer.read(bytes);
    DataBufferUtils.release(buffer);
    return bytes;
  }
}
