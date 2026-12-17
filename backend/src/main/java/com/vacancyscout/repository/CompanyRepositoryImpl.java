package com.vacancyscout.repository;

import com.vacancyscout.model.Company;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.query.Update;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Repository
public class CompanyRepositoryImpl implements CompanyRepositoryCustom {

  private final R2dbcEntityTemplate entityTemplate;

  public CompanyRepositoryImpl(R2dbcEntityTemplate entityTemplate) {
    this.entityTemplate = entityTemplate;
  }

  @Override
  public Mono<Company> update(Company company) {
    Update update =
        Update.update("name", company.name())
            .set("careersUrl", company.careersUrl())
            .set("websiteUrl", company.websiteUrl())
            .set("description", company.description())
            .set("isActive", company.isActive())
            .set("lastScanAt", company.lastScanAt())
            .set("scanStatus", company.scanStatus())
            .set("scanError", company.scanError())
            .set("createdAt", company.createdAt())
            .set("updatedAt", company.updatedAt());
    return entityTemplate
        .update(Company.class)
        .matching(Query.query(Criteria.where("id").is(company.id())))
        .apply(update)
        .flatMap(rows -> rows > 0 ? Mono.just(company) : Mono.empty());
  }
}
