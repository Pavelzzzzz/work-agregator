package com.vacancyscout.ingestion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SkillExtractorTest {

  private static final String VOCABULARY =
      "Java,Python,JavaScript,Go=Golang,Node.js=Nodejs,REST=RESTful,Docker,C++,C#";

  private final SkillExtractor extractor = new SkillExtractor(VOCABULARY);

  @Test
  void extract_findsKnownSkillsInAppearanceOrder() {
    assertThat(extractor.extract("Docker and Java, then Python"))
        .containsExactly("Docker", "Java", "Python");
  }

  @Test
  void extract_longerTermWinsOverShorterPrefix() {
    // "JavaScript" must not be recorded as "Java"
    assertThat(extractor.extract("JavaScript")).containsExactly("JavaScript");
    assertThat(extractor.extract("Java and JavaScript")).containsExactly("Java", "JavaScript");
  }

  @Test
  void extract_doesNotMatchInsideOtherWords() {
    assertThat(extractor.extract("Google guides restaurant Dockerized")).isEmpty();
  }

  @Test
  void extract_matchesTermAdjacentToPunctuationAndCyrillic() {
    assertThat(extractor.extract("Java-приложений, опыт с Docker."))
        .containsExactly("Java", "Docker");
  }

  @Test
  void extract_isCaseInsensitiveAndCanonicalizes() {
    assertThat(extractor.extract("java JAVA Java")).containsExactly("Java");
    assertThat(extractor.extract("javascript")).containsExactly("JavaScript");
  }

  @Test
  void extract_symbolsMatchAtWordBounds() {
    assertThat(extractor.extract("C++ и C# в проекте")).containsExactly("C++", "C#");
  }

  @Test
  void extract_aliasesAreRecordedUnderCanonicalName() {
    assertThat(extractor.extract("Golang")).containsExactly("Go");
    assertThat(extractor.extract("Go and Golang")).containsExactly("Go");
    assertThat(extractor.extract("Nodejs и Node.js")).containsExactly("Node.js");
    assertThat(extractor.extract("RESTful API")).containsExactly("REST");
  }

  @Test
  void extract_nullOrBlankText_returnsEmpty() {
    assertThat(extractor.extract(null)).isEmpty();
    assertThat(extractor.extract("  ")).isEmpty();
  }

  @Test
  void extract_duplicateOccurrences_returnedOnce() {
    assertThat(extractor.extract("Java. More Java. Even more java.")).containsExactly("Java");
  }

  @Test
  void emptyVocabulary_neverMatches() {
    var empty = new SkillExtractor("");
    assertThat(empty.extract("Java Docker Go")).isEmpty();
    assertThat(empty.extract(null)).isEmpty();
  }

  @Test
  void vocabularyEntriesAreTrimmedAndDeduplicated() {
    var messy = new SkillExtractor(" Java , java ,Java, , ");
    assertThat(messy.extract("Java and java")).containsExactly("Java");
  }
}
