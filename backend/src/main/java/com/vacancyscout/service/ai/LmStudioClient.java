package com.vacancyscout.service.ai;

import com.vacancyscout.config.WebClientSupport;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Client for the LM Studio OpenAI-compatible API ({@code /v1/chat/completions}). The server runs
 * locally, so there is no API key; failures surface as {@link AiGenerationException}.
 */
@Component
public class LmStudioClient {

  private final WebClient webClient;
  private final String model;
  private final double temperature;
  private final int maxTokens;
  private final Duration timeout;
  private final ObjectMapper objectMapper;

  @Autowired
  public LmStudioClient(
      ObjectMapper objectMapper,
      @Value("${ai.lmstudio.base-url:http://localhost:1234/v1}") String baseUrl,
      @Value("${ai.lmstudio.model:qwen/qwen4-35b-a3b}") String model,
      @Value("${ai.lmstudio.temperature:0.7}") double temperature,
      @Value("${ai.lmstudio.max-tokens:1024}") int maxTokens,
      @Value("${ai.lmstudio.timeout-ms:120000}") long timeoutMs) {
    this(
        objectMapper,
        model,
        temperature,
        maxTokens,
        Duration.ofMillis(timeoutMs),
        WebClient.builder()
            .baseUrl(baseUrl)
            .exchangeStrategies(WebClientSupport.exchangeStrategies())
            .build());
  }

  LmStudioClient(
      ObjectMapper objectMapper,
      String model,
      double temperature,
      int maxTokens,
      Duration timeout,
      WebClient webClient) {
    this.objectMapper = objectMapper;
    this.model = model;
    this.temperature = temperature;
    this.maxTokens = maxTokens;
    this.timeout = timeout;
    this.webClient = webClient;
  }

  /** Sends a system+user chat completion request and returns the assistant message text. */
  public Mono<String> complete(String systemPrompt, String userPrompt) {
    Map<String, Object> payload =
        Map.of(
            "model",
            model,
            "temperature",
            temperature,
            "max_tokens",
            maxTokens,
            "stream",
            false,
            "messages",
            List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)));

    return webClient
        .post()
        .uri("/chat/completions")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(payload)
        .retrieve()
        .bodyToMono(String.class)
        .timeout(timeout)
        .map(this::extractContent)
        .switchIfEmpty(
            Mono.error(new AiGenerationException("LM Studio returned an empty response")))
        .onErrorMap(this::toAiException);
  }

  private Throwable toAiException(Throwable error) {
    if (error instanceof AiGenerationException) {
      return error;
    }
    return new AiGenerationException("LM Studio request failed: " + error.getMessage(), error);
  }

  private String extractContent(String rawBody) {
    JsonNode root = objectMapper.readTree(rawBody);
    JsonNode content = root.path("choices").path(0).path("message").path("content");
    if (content.isMissingNode() || content.asText().isBlank()) {
      throw new AiGenerationException("LM Studio response contained no message content");
    }
    return content.asText().trim();
  }
}
