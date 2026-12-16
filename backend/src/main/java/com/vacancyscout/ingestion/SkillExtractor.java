package com.vacancyscout.ingestion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Extracts known technology skills from free text.
 *
 * <p>The vocabulary is configuration ({@code ingestion.skills} in application.yml,
 * comma-separated), so extending it is a config change rather than a code change. Each entry is
 * either a plain term ({@code Java}) or a canonical term with an alias ({@code Go=Golang}): aliases
 * are matched in text but recorded under the canonical name, which keeps the skills facet free of
 * duplicates like "Go"/"Golang" or "Node.js"/"Nodejs".
 *
 * <p>Matching is case-insensitive, longest-term-first (so "JavaScript" wins over "Java" inside the
 * same word) and bounded by non-alphanumeric lookarounds (so "Go" does not match inside "Google",
 * "UI" inside "guide" or "REST" inside "restaurant"). Results are returned in first-appearance
 * order without duplicates, in the canonical form from the vocabulary.
 */
@Component
public class SkillExtractor {

  private static final Pattern NEVER_MATCHES = Pattern.compile("(?!)");

  private final Pattern pattern;
  private final Map<String, String> canonicalForms;

  public SkillExtractor(@Value("${ingestion.skills:}") String skillsConfig) {
    var matchTerms = new ArrayList<String>();
    var seen = new LinkedHashSet<String>();
    var canonicalForms = new LinkedHashMap<String, String>();

    for (var raw : skillsConfig.split(",")) {
      var entry = raw.trim();
      if (entry.isEmpty()) {
        continue;
      }
      var separator = entry.indexOf('=');
      var canonical = (separator >= 0 ? entry.substring(0, separator) : entry).trim();
      if (canonical.isEmpty()) {
        continue;
      }
      addTerm(matchTerms, seen, canonical);
      canonicalForms.putIfAbsent(canonical.toLowerCase(Locale.ROOT), canonical);
      if (separator >= 0) {
        var alias = entry.substring(separator + 1).trim();
        if (!alias.isEmpty()) {
          addTerm(matchTerms, seen, alias);
          canonicalForms.putIfAbsent(alias.toLowerCase(Locale.ROOT), canonical);
        }
      }
    }

    // longest first so the alternation prefers "JavaScript" over "Java" at the same position
    matchTerms.sort(Comparator.comparingInt(String::length).reversed());
    this.pattern =
        matchTerms.isEmpty()
            ? NEVER_MATCHES
            : Pattern.compile(
                "(?<![A-Za-z0-9])(" + alternation(matchTerms) + ")(?![A-Za-z0-9])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    this.canonicalForms = Map.copyOf(canonicalForms);
  }

  /** Returns known skills found in {@code text}, in first-appearance order, without duplicates. */
  public List<String> extract(String text) {
    if (text == null || text.isBlank()) {
      return List.of();
    }
    var found = new LinkedHashSet<String>();
    var matcher = pattern.matcher(text);
    while (matcher.find()) {
      var matched = matcher.group(1);
      found.add(canonicalForms.getOrDefault(matched.toLowerCase(Locale.ROOT), matched));
    }
    return List.copyOf(found);
  }

  private static void addTerm(List<String> terms, Set<String> seen, String term) {
    if (seen.add(term)) {
      terms.add(term);
    }
  }

  private static String alternation(List<String> terms) {
    var sb = new StringBuilder();
    for (var term : terms) {
      if (sb.length() > 0) {
        sb.append('|');
      }
      sb.append(Pattern.quote(term));
    }
    return sb.toString();
  }
}
