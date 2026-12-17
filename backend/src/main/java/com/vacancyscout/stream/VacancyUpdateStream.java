package com.vacancyscout.stream;

import com.vacancyscout.dto.VacancyUpdateEvent;
import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.data.redis.connection.ReactiveRedisConnectionFactory;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.ReactiveRedisMessageListenerContainer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;
import reactor.util.retry.Retry;
import tools.jackson.databind.json.JsonMapper;

/**
 * Multicast hub for vacancy update events. When a reactive Redis connection factory is available,
 * events are bridged through a Redis pub/sub channel so that every application replica receives
 * them; without Redis the events stay in-process.
 */
@Component
public class VacancyUpdateStream implements DisposableBean {
  public static final String CHANNEL = "vacancy-updates";
  private static final Logger LOG = LoggerFactory.getLogger(VacancyUpdateStream.class);
  private static final Duration RESUBSCRIBE_DELAY = Duration.ofSeconds(5);

  private final Sinks.Many<VacancyUpdateEvent> sink =
      Sinks.many().multicast().onBackpressureBuffer();
  private final ReactiveRedisConnectionFactory connectionFactory;
  private final ReactiveRedisTemplate<String, String> redisTemplate;
  private final JsonMapper jsonMapper = JsonMapper.builder().build();
  private ReactiveRedisMessageListenerContainer listenerContainer;

  public VacancyUpdateStream(Optional<ReactiveRedisConnectionFactory> connectionFactory) {
    this.connectionFactory = connectionFactory.orElse(null);
    this.redisTemplate =
        this.connectionFactory == null
            ? null
            : new ReactiveRedisTemplate<>(
                this.connectionFactory, RedisSerializationContext.string());
  }

  @PostConstruct
  void subscribeToRedis() {
    if (redisTemplate == null) {
      return;
    }
    listenerContainer = new ReactiveRedisMessageListenerContainer(connectionFactory);
    Flux.defer(() -> listenerContainer.receive(ChannelTopic.of(CHANNEL)))
        .map(message -> jsonMapper.readValue(message.getMessage(), VacancyUpdateEvent.class))
        .retryWhen(Retry.fixedDelay(Long.MAX_VALUE, RESUBSCRIBE_DELAY))
        .subscribe(
            sink::tryEmitNext,
            error -> LOG.error("Redis vacancy-updates subscription terminated", error));
  }

  public void publish(VacancyUpdateEvent event) {
    if (redisTemplate == null) {
      sink.tryEmitNext(event);
      return;
    }
    redisTemplate
        .convertAndSend(CHANNEL, jsonMapper.writeValueAsString(event))
        .subscribe(
            count -> LOG.debug("Published vacancy update event to channel {}", CHANNEL),
            error -> {
              // Best-effort delivery: keep local subscribers fed when Redis is unavailable.
              LOG.warn("Failed to publish vacancy update event to Redis", error);
              sink.tryEmitNext(event);
            });
  }

  public Flux<VacancyUpdateEvent> stream() {
    return sink.asFlux();
  }

  @Override
  public void destroy() {
    if (listenerContainer != null) {
      listenerContainer.destroy();
    }
  }
}
