package com.vacancyscout.service.ai;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class LmStudioClientTest {
  private static WireMockServer wireMock;
  private static LmStudioClient client;

  @BeforeAll
  static void startServer() {
    wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
    wireMock.start();
    ObjectMapper objectMapper = JsonMapper.builder().build();
    client =
        new LmStudioClient(
            objectMapper,
            "test-model",
            0.5,
            256,
            Duration.ofSeconds(10),
            WebClient.builder().baseUrl("http://localhost:" + wireMock.port() + "/v1").build());
  }

  @AfterAll
  static void stopServer() {
    wireMock.stop();
  }

  @BeforeEach
  void resetStubs() {
    wireMock.resetAll();
  }

  @Test
  void complete_shouldReturnAssistantMessage() {
    wireMock.stubFor(
        post(urlPathEqualTo("/v1/chat/completions"))
            .willReturn(
                aResponse()
                    .withHeader("Content-Type", "application/json")
                    .withBody(
                        """
                        {"choices":[{"message":{"role":"assistant","content":" Dear Sir,\\nI am writing..."}}]}
                        """)));

    String result = client.complete("system prompt", "user prompt").block();

    assertThat(result).startsWith("Dear Sir,").contains("I am writing");
    wireMock.verify(
        1,
        postRequestedFor(urlPathEqualTo("/v1/chat/completions"))
            .withRequestBody(matchingJsonPath("$.model", equalTo("test-model"))));
  }

  @Test
  void complete_emptyContent_shouldFail() {
    wireMock.stubFor(
        post(anyUrl())
            .willReturn(
                aResponse()
                    .withHeader("Content-Type", "application/json")
                    .withBody("{\"choices\":[]}")));

    assertThatThrownBy(() -> client.complete("s", "u").block())
        .isInstanceOf(AiGenerationException.class)
        .hasMessageContaining("no message content");
  }

  @Test
  void complete_serverError_shouldWrapInAiException() {
    wireMock.stubFor(post(anyUrl()).willReturn(aResponse().withStatus(500).withBody("boom")));

    assertThatThrownBy(() -> client.complete("s", "u").block())
        .isInstanceOf(AiGenerationException.class)
        .hasMessageContaining("LM Studio request failed");
  }

  @Test
  void complete_malformedJson_shouldWrapInAiException() {
    wireMock.stubFor(
        post(anyUrl())
            .willReturn(
                aResponse().withHeader("Content-Type", "application/json").withBody("not json")));

    assertThatThrownBy(() -> client.complete("s", "u").block())
        .isInstanceOf(AiGenerationException.class);
  }
}
