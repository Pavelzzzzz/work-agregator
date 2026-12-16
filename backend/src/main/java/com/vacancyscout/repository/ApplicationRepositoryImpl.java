package com.vacancyscout.repository;

import com.vacancyscout.model.Application;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.query.Update;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Repository
public class ApplicationRepositoryImpl implements ApplicationRepositoryCustom {

  private final R2dbcEntityTemplate entityTemplate;

  public ApplicationRepositoryImpl(R2dbcEntityTemplate entityTemplate) {
    this.entityTemplate = entityTemplate;
  }

  @Override
  public Mono<Boolean> markSent(UUID id, LocalDateTime sentAt) {
    return update(
        id,
        Update.update("status", Application.STATUS_SENT)
            .set("sentAt", sentAt)
            .set("updatedAt", LocalDateTime.now()));
  }

  @Override
  public Mono<Boolean> updateCoverLetter(UUID id, String coverLetter) {
    return update(
        id, Update.update("coverLetter", coverLetter).set("updatedAt", LocalDateTime.now()));
  }

  private Mono<Boolean> update(UUID id, Update update) {
    return entityTemplate
        .update(Application.class)
        .matching(Query.query(Criteria.where("id").is(id)))
        .apply(update)
        .map(rows -> rows > 0);
  }
}
