package com.vacancyscout.service.resume;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.vacancyscout.config.DefaultUser;
import com.vacancyscout.model.Resume;
import com.vacancyscout.repository.ResumeRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reactor.core.publisher.Mono;

class ResumeServiceTest {

  private ResumeRepository resumeRepository;
  private ResumeService service;

  @TempDir Path tempDir;

  @BeforeEach
  void setUp() {
    resumeRepository = mock(ResumeRepository.class);
    PdfTextExtractor extractor = new PdfTextExtractor();
    service = new ResumeService(resumeRepository, extractor, tempDir.toString());
  }

  private byte[] samplePdf() throws IOException {
    try (PDDocument document = new PDDocument();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      PDPage page = new PDPage();
      document.addPage(page);
      try (PDPageContentStream content =
          new PDPageContentStream(
              document, page, PDPageContentStream.AppendMode.APPEND, true, true)) {
        content.beginText();
        content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
        content.newLineAtOffset(50, 700);
        content.showText("Backend developer resume");
        content.endText();
      }
      document.save(out);
      return out.toByteArray();
    }
  }

  @Test
  void upload_persistsExtractedContentAndFile() throws IOException {
    byte[] pdf = samplePdf();
    when(resumeRepository.save(any(Resume.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

    Resume saved = service.upload("my cv.pdf", pdf).block();

    assertThat(saved).isNotNull();
    assertThat(saved.userId()).isEqualTo(DefaultUser.ID);
    assertThat(saved.content()).contains("Backend developer resume");
    assertThat(saved.filePath()).startsWith(tempDir.toString());
    assertThat(Files.exists(Path.of(saved.filePath()))).isTrue();
    verify(resumeRepository).save(any(Resume.class));
  }

  @Test
  void upload_sanitizesFileName() throws IOException {
    byte[] pdf = samplePdf();
    when(resumeRepository.save(any(Resume.class)))
        .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

    Resume saved = service.upload("../../etc/passwd.pdf", pdf).block();

    assertThat(saved).isNotNull();
    assertThat(saved.filePath()).doesNotContain("..");
    assertThat(Path.of(saved.filePath()).getParent()).isEqualTo(tempDir);
  }

  @Test
  void delete_delegatesToRepository() {
    when(resumeRepository.deleteByIdAndUserId(any(), any())).thenReturn(Mono.empty());
    java.util.UUID id = java.util.UUID.randomUUID();

    service.delete(id).block();

    verify(resumeRepository).deleteByIdAndUserId(id, DefaultUser.ID);
  }
}
