package com.vacancyscout.controller;

import com.vacancyscout.dto.EventType;
import com.vacancyscout.dto.VacancyUpdateEvent;
import com.vacancyscout.stream.VacancyUpdateStream;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.codec.ServerSentEvent;
import reactor.test.StepVerifier;

class VacancyUpdatesControllerTest {

  @Test
  void updates_filtersEventsOlderThanSince() {
    VacancyUpdateStream stream = new VacancyUpdateStream(Optional.empty());
    VacancyUpdatesController controller = new VacancyUpdatesController(stream, 0);
    LocalDateTime since = LocalDateTime.now();

    StepVerifier.create(controller.updates(since.toString()).take(1))
        .then(() -> {
          stream.publish(event(since.minusDays(1)));
          stream.publish(event(since.plusDays(1)));
        })
        .expectNextMatches(sse -> sse.data() != null && sse.data().postedAt().isAfter(since))
        .verifyComplete();
  }

  @Test
  void updates_emitsHeartbeatComments() {
    VacancyUpdateStream stream = new VacancyUpdateStream(Optional.empty());
    VacancyUpdatesController controller = new VacancyUpdatesController(stream, 1000);

    StepVerifier.withVirtualTime(() -> controller.updates(null).take(2))
        .expectSubscription()
        .thenAwait(Duration.ofSeconds(1))
        .expectNextMatches(VacancyUpdatesControllerTest::isHeartbeat)
        .thenAwait(Duration.ofSeconds(1))
        .expectNextMatches(VacancyUpdatesControllerTest::isHeartbeat)
        .verifyComplete();
  }

  @Test
  void updates_withoutHeartbeatOnlyEmitsDataEvents() {
    VacancyUpdateStream stream = new VacancyUpdateStream(Optional.empty());
    VacancyUpdatesController controller = new VacancyUpdatesController(stream, 0);
    VacancyUpdateEvent event = event(LocalDateTime.now());

    StepVerifier.create(controller.updates(null).take(1))
        .then(() -> stream.publish(event))
        .expectNextMatches(sse -> event.equals(sse.data()) && sse.comment() == null)
        .verifyComplete();
  }

  private static boolean isHeartbeat(ServerSentEvent<VacancyUpdateEvent> sse) {
    return sse.data() == null && "heartbeat".equals(sse.comment());
  }

  private static VacancyUpdateEvent event(LocalDateTime postedAt) {
    return new VacancyUpdateEvent(
        UUID.randomUUID(),
        UUID.randomUUID(),
        "Java Developer",
        "EPAM Systems",
        postedAt,
        "rabota.by",
        EventType.NEW,
        "https://rabota.by/vacancy/1");
  }

  @Test
  void updates_parsesInvalidSinceGracefully() {
    VacancyUpdateStream stream = new VacancyUpdateStream(Optional.empty());
    VacancyUpdatesController controller = new VacancyUpdatesController(stream, 0);

    StepVerifier.create(controller.updates("not-a-date").take(1))
        .then(() -> stream.publish(event(LocalDateTime.MIN.plusDays(1))))
        .expectNextMatches(sse -> sse.data() != null)
        .verifyComplete();
  }

  @Test
  void updates_heartbeatDisabledWhenNegative() {
    VacancyUpdateStream stream = new VacancyUpdateStream(Optional.empty());
    VacancyUpdatesController controller = new VacancyUpdatesController(stream, -1);

    StepVerifier.create(controller.updates(null).take(1))
        .then(() -> stream.publish(event(LocalDateTime.now())))
        .expectNextMatches(sse -> sse.data() != null && sse.comment() == null)
        .verifyComplete();
  }
}
