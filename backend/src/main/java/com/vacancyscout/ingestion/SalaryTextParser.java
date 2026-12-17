package com.vacancyscout.ingestion;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.util.StringUtils;

/**
 * Parses free-form salary strings from RSS descriptions ("от 3 000 до 3 500 Br", "до 100 $", ...).
 * Structured salary data from the vacancy detail page is handled by {@link
 * RabotaByVacancyDetailFetcher} instead.
 */
final class SalaryTextParser {

  // rabota.by formats thousands with spaces/NBSP ("от 3 000 до 3 500 Br"), so a number may
  // contain grouped digits separated by space-like characters.
  private static final String NUM =
      "\\d{1,3}(?:[ \u00a0\u2009\u202f]\\d{3})+(?:[.,]\\d+)?|\\d+(?:[.,]\\d+)?";
  private static final String CUR = "(BYN|USD|EUR|RUB|б\\.р\\.|\\$)";
  private static final Pattern SALARY_RANGE =
      Pattern.compile(
          "(" + NUM + ")\\s*(?:-|–|до)\\s*(" + NUM + ")\\s*(" + CUR + ")?",
          Pattern.CASE_INSENSITIVE);
  private static final Pattern SALARY_MAX_ONLY =
      Pattern.compile("до\\s*(" + NUM + ")\\s*(" + CUR + ")?", Pattern.CASE_INSENSITIVE);
  private static final Pattern SALARY_MIN_ONLY =
      Pattern.compile("от\\s*(" + NUM + ")\\s*(" + CUR + ")?", Pattern.CASE_INSENSITIVE);
  private static final Pattern SALARY_SINGLE =
      Pattern.compile("(" + NUM + ")\\s*(" + CUR + ")?", Pattern.CASE_INSENSITIVE);

  private SalaryTextParser() {}

  /** Returns the parsed salary, or {@code null} when the text carries no recognizable amount. */
  static RabotaByVacancyDetailFetcher.Salary parse(String raw) {
    if (!StringUtils.hasText(raw) || "не указан".equalsIgnoreCase(raw.trim())) {
      return null;
    }
    // Normalize exotic space separators (NBSP, thin spaces) to plain spaces so that
    // \s-based patterns work uniformly.
    var normalized = raw.replace('\u00a0', ' ').replace('\u2009', ' ').replace('\u202f', ' ');
    var m = SALARY_RANGE.matcher(normalized);
    if (m.find()) {
      var min = parseDecimal(m.group(1));
      var max = parseDecimal(m.group(2));
      var cur = m.group(3);
      return new RabotaByVacancyDetailFetcher.Salary(min, max, normalizeCurrency(cur));
    }
    m = SALARY_MAX_ONLY.matcher(normalized);
    if (m.find()) {
      return new RabotaByVacancyDetailFetcher.Salary(
          null, parseDecimal(m.group(1)), normalizeCurrency(m.group(2)));
    }
    m = SALARY_MIN_ONLY.matcher(normalized);
    if (m.find()) {
      return new RabotaByVacancyDetailFetcher.Salary(
          parseDecimal(m.group(1)), null, normalizeCurrency(m.group(2)));
    }
    m = SALARY_SINGLE.matcher(normalized);
    if (m.find()) {
      var val = parseDecimal(m.group(1));
      var cur = m.group(2);
      return new RabotaByVacancyDetailFetcher.Salary(val, null, normalizeCurrency(cur));
    }
    return null;
  }

  private static BigDecimal parseDecimal(String s) {
    if (s == null) {
      return null;
    }
    try {
      // Drop thousands separators (space, NBSP, thin spaces) before parsing.
      return new BigDecimal(s.replaceAll("[^0-9.,]", "").replace(",", "."));
    } catch (Exception e) {
      return null;
    }
  }

  private static String normalizeCurrency(String cur) {
    if (cur == null) {
      return "BYN";
    }
    return switch (cur.toUpperCase(Locale.ROOT)) {
      case "RUB" -> "RUB";
      case "USD", "$" -> "USD";
      case "EUR" -> "EUR";
      case "Б.Р." -> "BYN";
      default -> "BYN";
    };
  }
}
