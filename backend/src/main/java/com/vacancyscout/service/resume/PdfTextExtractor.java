package com.vacancyscout.service.resume;

import java.io.IOException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/** Extracts plain text from uploaded PDF resumes using PDFBox. */
@Component
public class PdfTextExtractor {

  /** Returns the resume text; the caller decides how to store or truncate it. */
  public String extract(byte[] pdfBytes) {
    if (pdfBytes == null || pdfBytes.length == 0) {
      throw new PdfParseException("Uploaded file is empty", null);
    }
    try (PDDocument document = Loader.loadPDF(pdfBytes)) {
      String text = new PDFTextStripper().getText(document);
      if (text == null || text.isBlank()) {
        throw new PdfParseException("PDF contains no extractable text", null);
      }
      return text.strip();
    } catch (IOException e) {
      throw new PdfParseException("Failed to parse PDF: " + e.getMessage(), e);
    }
  }
}
