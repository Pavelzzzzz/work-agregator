package com.vacancyscout.ingestion;

import com.vacancyscout.config.WebClientSupport;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class RabotaByVacancyDetailFetcher {

  private static final Logger LOG = LoggerFactory.getLogger(RabotaByVacancyDetailFetcher.class);

  /**
   * Substrings that mark a heading line as opening the requirements section. rabota.by authors use
   * many phrasings, so headings are matched by stem rather than by exact wording.
   */
  private static final List<String> REQUIREMENT_HEADING_KEYWORDS =
      List.of("требован", "пожелан", "навык", "ожидан", "ищем", "кандидат", "полезн");

  private static final List<String> RESPONSIBILITY_HEADING_KEYWORDS =
      List.of("обязанност", "задача", "предстоит");
  private static final Set<String> INLINE_TAGS =
      Set.of(
          "a", "b", "strong", "i", "em", "span", "small", "code", "u", "sub", "sup", "mark", "abbr",
          "q");
  private static final Set<String> SKIP_TAGS = Set.of("script", "style", "noscript");
  private static final int MAX_HEADING_LENGTH = 120;

  private final WebClient webClient;
  private final ObjectMapper objectMapper;
  private final SkillExtractor skillExtractor;

  public RabotaByVacancyDetailFetcher(ObjectMapper objectMapper, SkillExtractor skillExtractor) {
    this.objectMapper = objectMapper;
    this.skillExtractor = skillExtractor;
    this.webClient =
        WebClient.builder()
            .exchangeStrategies(WebClientSupport.exchangeStrategies())
            .defaultHeader("User-Agent", "VacancyScout/1.0")
            .build();
  }

  public Mono<VacancyDetail> fetch(String url) {
    return fetchWithStatus(url).mapNotNull(DetailFetchResult::detail);
  }

  /**
   * Fetches a vacancy page and reports whether the source says the vacancy is gone (HTTP 404/410)
   * or the attempt simply failed. Used by the periodic refresh to distinguish a deleted vacancy
   * from a transient network/HTTP error.
   */
  public Mono<DetailFetchResult> fetchWithStatus(String url) {
    return webClient
        .get()
        .uri(url)
        .exchangeToMono(response -> {
          int code = response.statusCode().value();
          if (code == 404 || code == 410) {
            return response.releaseBody().thenReturn(new DetailFetchResult(null, true));
          }
          if (!response.statusCode().is2xxSuccessful()) {
            return response.releaseBody().thenReturn(new DetailFetchResult(null, false));
          }
          return response
              .bodyToMono(String.class)
              .map(html -> new DetailFetchResult(parseHtml(html), false))
              .defaultIfEmpty(new DetailFetchResult(null, false));
        })
        .onErrorResume(e -> {
          LOG.error("Failed to fetch vacancy detail: {}", url, e);
          return Mono.just(new DetailFetchResult(null, false));
        });
  }

  public record DetailFetchResult(VacancyDetail detail, boolean gone) {}

  VacancyDetail parseHtml(String html) {
    var ldScript = Jsoup.parse(html).selectFirst("script[type=application/ld+json]");
    if (ldScript == null) {
      return null;
    }

    try {
      var root = objectMapper.readTree(ldScript.data());
      var title = path(root, "title");
      var company = path(root, "hiringOrganization", "name");
      var locality = path(root, "jobLocation", "address", "addressLocality");
      var country = path(root, "applicantLocationRequirements", "name");
      var datePosted = path(root, "datePosted");
      var description = path(root, "description");
      var identifier = path(root, "identifier", "value");
      var employmentType = path(root, "employmentType");

      var skills = new ArrayList<String>();
      var requirements = "";
      var responsibilities = "";

      if (description != null) {
        var sections = extractSections(description);
        requirements = sections.requirements();
        responsibilities = sections.responsibilities();
        skills.addAll(skillExtractor.extract(description));
      }

      return new VacancyDetail(
          identifier != null ? identifier : "",
          title,
          company,
          locality,
          country,
          datePosted,
          employmentType,
          description,
          requirements,
          responsibilities,
          skills,
          parseSalary(root));
    } catch (Exception e) {
      LOG.error("Failed to parse JSON-LD", e);
      return null;
    }
  }

  private String path(JsonNode node, String... fields) {
    for (var f : fields) {
      if (node == null) {
        return null;
      }
      node = node.get(f);
    }
    if (node != null) {
      return node.asText(null);
    }
    return null;
  }

  /**
   * Parses the schema.org {@code baseSalary} block: {@code {"currency": "BYN", "value":
   * {"minValue": ..., "maxValue": ...}}}. The value may also be a plain number or a {@code
   * QuantitativeValue} wrapper nesting the amount in a further {@code value} field, and baseSalary
   * itself may be an array of such objects.
   */
  private Salary parseSalary(JsonNode root) {
    var node = root == null ? null : root.get("baseSalary");
    if (node == null || node.isNull()) {
      return null;
    }
    if (node.isArray()) {
      for (var element : node) {
        var salary = parseSalaryNode(element);
        if (salary != null) {
          return salary;
        }
      }
      return null;
    }
    return parseSalaryNode(node);
  }

  private Salary parseSalaryNode(JsonNode node) {
    if (node == null || !node.isObject()) {
      return null;
    }
    var currency = path(node, "currency");
    var range = parseSalaryRange(node.get("value"), 0);
    if (range == null) {
      return null;
    }
    return new Salary(range.min(), range.max(), currency != null ? currency : "BYN");
  }

  /**
   * Resolves a schema.org salary value into a (min, max) pair. The node may be a plain number, a
   * {@code {minValue, maxValue}} object, or an object (e.g. QuantitativeValue) that wraps the
   * actual amount in a nested {@code value} field.
   */
  private static Range parseSalaryRange(JsonNode value, int depth) {
    if (value == null || value.isNull() || depth > 3) {
      return null;
    }
    if (value.isNumber()) {
      var amount = new BigDecimal(value.asText());
      return new Range(amount, amount);
    }
    if (value.isObject()) {
      var minNode = value.get("minValue");
      var maxNode = value.get("maxValue");
      var min = minNode != null && minNode.isNumber() ? new BigDecimal(minNode.asText()) : null;
      var max = maxNode != null && maxNode.isNumber() ? new BigDecimal(maxNode.asText()) : null;
      if (min != null || max != null) {
        return new Range(min, max);
      }
      return parseSalaryRange(value.get("value"), depth + 1);
    }
    return null;
  }

  private record Range(BigDecimal min, BigDecimal max) {}

  /** Salary parsed from the source page's structured data (schema.org baseSalary). */
  public record Salary(BigDecimal min, BigDecimal max, String currency) {}

  /** Requirements and responsibilities extracted from a vacancy description. */
  private record Sections(String requirements, String responsibilities) {}

  private enum Section {
    NONE,
    REQUIREMENTS,
    RESPONSIBILITIES
  }

  private Sections extractSections(String descriptionHtml) {
    var extractor = new SectionExtractor();
    extractor.walk(Jsoup.parseBodyFragment(descriptionHtml).body());
    return new Sections(
        String.join("\n", extractor.requirements), String.join("\n", extractor.responsibilities));
  }

  /**
   * Linearises a vacancy description into a sequence of text lines and routes each line to the
   * requirements or responsibilities bucket depending on the most recent heading-like line. A line
   * is treated as a heading when it is short, fully bold, and/or ends with a colon. This copes with
   * the markup variants rabota.by uses: {@code <p><strong>H</strong></p><ul>...}, bare {@code
   * <strong>H:</strong>} followed by a list, and flat {@code <strong>H:</strong><br/>...} flows
   * with bullet characters instead of list tags.
   */
  private static final class SectionExtractor {

    private final List<String> requirements = new ArrayList<>();
    private final List<String> responsibilities = new ArrayList<>();
    private Section current = Section.NONE;
    private boolean lineBoldOnly = true;

    void walk(Node parent) {
      var line = new StringBuilder();
      for (Node node : parent.childNodes()) {
        if (node instanceof TextNode textNode) {
          appendToLine(line, textNode.getWholeText(), false);
        } else if (node instanceof Element element) {
          walkElement(element, line);
        }
      }
      flushLine(line);
    }

    private void walkElement(Element element, StringBuilder line) {
      String tag = element.tagName();
      if (SKIP_TAGS.contains(tag)) {
        return;
      }
      if ("br".equals(tag)) {
        flushLine(line);
      } else if ("ul".equals(tag) || "ol".equals(tag)) {
        flushLine(line);
        for (var item : element.children()) {
          if ("li".equals(item.tagName())) {
            appendItem(normalize(item.text()));
          }
        }
      } else if (INLINE_TAGS.contains(tag)) {
        appendToLine(line, element.text(), "strong".equals(tag) || "b".equals(tag));
      } else {
        walk(element);
      }
    }

    private void appendToLine(StringBuilder line, String text, boolean boldSource) {
      if (!text.isBlank()) {
        lineBoldOnly = lineBoldOnly && boldSource;
      }
      line.append(text);
    }

    private void flushLine(StringBuilder line) {
      String text = normalize(line.toString());
      line.setLength(0);
      boolean boldOnly = lineBoldOnly;
      lineBoldOnly = true;
      if (text.isEmpty()) {
        return;
      }
      if (isHeading(text, boldOnly)) {
        current = classify(text);
        return;
      }
      appendItem(text);
    }

    private void appendItem(String text) {
      List<String> target =
          switch (current) {
            case REQUIREMENTS -> requirements;
            case RESPONSIBILITIES -> responsibilities;
            case NONE -> null;
          };
      if (target != null) {
        target.add(text);
      }
    }

    private static boolean isHeading(String text, boolean boldOnly) {
      if (text.length() > MAX_HEADING_LENGTH) {
        return false;
      }
      return text.endsWith(":") || boldOnly;
    }

    private static Section classify(String text) {
      String lower = text.toLowerCase(Locale.ROOT);
      if (containsKeyword(lower, RESPONSIBILITY_HEADING_KEYWORDS)) {
        return Section.RESPONSIBILITIES;
      }
      if (containsKeyword(lower, REQUIREMENT_HEADING_KEYWORDS)) {
        return Section.REQUIREMENTS;
      }
      return Section.NONE;
    }

    private static boolean containsKeyword(String text, List<String> keywords) {
      return keywords.stream().anyMatch(text::contains);
    }

    private static String normalize(String text) {
      return text.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
    }
  }

  public record VacancyDetail(
      String id,
      String title,
      String companyName,
      String locality,
      String country,
      String datePosted,
      String employmentType,
      String description,
      String requirements,
      String responsibilities,
      List<String> skills,
      Salary salary) {}
}
