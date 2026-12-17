package com.vacancyscout.controller;

import com.vacancyscout.dto.VacancyUpdateEvent;
import com.vacancyscout.stream.VacancyUpdateStream;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/vacancies")
public class VacancyUpdatesController {
  private final VacancyUpdateStream vacancyUpdateStream;
  private final Duration heartbeatInterval;

  public VacancyUpdatesController(
      VacancyUpdateStream vacancyUpdateStream,
      @Value("${vacancy.sse.heartbeat-ms:30000}") long heartbeatMs) {
    this.vacancyUpdateStream = vacancyUpdateStream;
    this.heartbeatInterval = Duration.ofMillis(heartbeatMs);
  }

  @GetMapping(value = "/updates", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public Flux<ServerSentEvent<VacancyUpdateEvent>> updates(
      @RequestParam(value = "since", required = false) String since) {
    LocalDateTime sinceTime;
    if (since != null) {
      try {
        sinceTime = LocalDateTime.parse(since);
      } catch (DateTimeParseException ex) {
        sinceTime = LocalDateTime.MIN;
      }
    } else {
      sinceTime = LocalDateTime.MIN;
    }
    LocalDateTime effectiveSince = sinceTime;
    Flux<ServerSentEvent<VacancyUpdateEvent>> events =
        vacancyUpdateStream.stream()
            .filter(ev -> ev.postedAt() != null && ev.postedAt().isAfter(effectiveSince))
            .map(ev -> ServerSentEvent.<VacancyUpdateEvent>builder().data(ev).build());
    Flux<ServerSentEvent<VacancyUpdateEvent>> heartbeat =
        heartbeatInterval.isNegative() || heartbeatInterval.isZero()
            ? Flux.never()
            : Flux.interval(heartbeatInterval)
                .map(tick ->
                    ServerSentEvent.<VacancyUpdateEvent>builder().comment("heartbeat").build());
    return Flux.merge(events, heartbeat);
  }
}
