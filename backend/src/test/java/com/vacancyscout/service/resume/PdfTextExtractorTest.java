package com.vacancyscout.service.resume;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

class PdfTextExtractorTest {

  private final PdfTextExtractor extractor = new PdfTextExtractor();

  private byte[] samplePdf(String text) throws IOException {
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
        content.showText(text);
        content.endText();
      }
      document.save(out);
      return out.toByteArray();
    }
  }

  @Test
  void extract_validPdf_returnsText() throws IOException {
    byte[] pdf = samplePdf("John Smith Java Developer resume");

    String text = extractor.extract(pdf);

    assertThat(text).contains("John Smith Java Developer resume");
  }

  @Test
  void extract_nullBytes_throwsPdfParseException() {
    assertThatThrownBy(() -> extractor.extract(null))
        .isInstanceOf(PdfParseException.class)
        .hasMessageContaining("empty");
  }

  @Test
  void extract_emptyBytes_throwsPdfParseException() {
    assertThatThrownBy(() -> extractor.extract(new byte[0]))
        .isInstanceOf(PdfParseException.class)
        .hasMessageContaining("empty");
  }

  @Test
  void extract_garbageBytes_throwsPdfParseException() {
    assertThatThrownBy(() -> extractor.extract(new byte[] {1, 2, 3, 4, 5}))
        .isInstanceOf(PdfParseException.class)
        .hasMessageContaining("Failed to parse PDF");
  }
}
