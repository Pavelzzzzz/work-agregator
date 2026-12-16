package com.vacancyscout.ingestion;

import com.vacancyscout.config.WebClientSupport;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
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
  private static final Pattern JSON_LD_PATTERN =
      Pattern.compile(
          "<script[^>]*type=\"application/ld\\+json\"[^>]*>(.*?)</script>", Pattern.DOTALL);

  private final WebClient webClient;
  private final ObjectMapper objectMapper;

  public RabotaByVacancyDetailFetcher(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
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
    var m = JSON_LD_PATTERN.matcher(html);
    if (!m.find()) {
      return null;
    }

    try {
      var root = objectMapper.readTree(m.group(1));
      var title = path(root, "title");
      var company = path(root, "hiringOrganization", "name");
      var locality = path(root, "jobLocation", "address", "addressLocality");
      var country = path(root, "applicantLocationRequirements", "name");
      var datePosted = path(root, "datePosted");
      var description = path(root, "description");
      var identifier = path(root, "identifier", "value");
      var employmentType = path(root, "employmentType");

      var requirements = new StringBuilder();
      var responsibilities = new StringBuilder();
      var skills = new ArrayList<String>();

      if (description != null) {
        var reqM =
            Pattern.compile(
                    "(?:требовани|пожелани).*?</p>\\s*<ul>(.*?)</ul>",
                    Pattern.DOTALL | Pattern.CASE_INSENSITIVE)
                .matcher(description);
        if (reqM.find()) {
          requirements.append(reqM.group(1).replaceAll("<[^>]+>", "").trim());
        }

        var respM =
            Pattern.compile("<p><strong>(.*?)</strong></p>\\s*<ul>(.*?)</ul>", Pattern.DOTALL)
                .matcher(description);
        while (respM.find()) {
          var header = respM.group(1).toLowerCase(java.util.Locale.ROOT);
          if (header.contains("предстоит")
              || header.contains("обязанност")
              || header.contains("задача")) {
            responsibilities.append(respM.group(2).replaceAll("<[^>]+>", "").trim());
          }
        }

        var skillM =
            Pattern.compile(
                    "(?:Java|Python|JavaScript|TypeScript|SQL|React|Angular|Vue|Spring|Docker"
                        + "|Kubernetes|AWS|Azure|GCP|Git|Linux|PostgreSQL|MongoDB|Redis|Kafka"
                        + "|Node\\.?js|Go|Rust|C\\+\\+|C#|PHP|Ruby|Scala|Kotlin|Swift|Flutter"
                        + "|Terraform|Ansible|Jenkins|CI/CD|Machine Learning|Deep Learning|NLP"
                        + "|TensorFlow|PyTorch|Hadoop|Spark|NoSQL|REST|GraphQL|UX|UI|Figma|Agile|Scrum)",
                    Pattern.CASE_INSENSITIVE)
                .matcher(description);
        while (skillM.find()) {
          var skill = skillM.group().trim();
          if (!skills.contains(skill)) {
            skills.add(skill);
          }
        }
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
          requirements.toString(),
          responsibilities.toString(),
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
