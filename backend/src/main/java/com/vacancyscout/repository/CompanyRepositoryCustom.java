package com.vacancyscout.repository;

import com.vacancyscout.model.Company;
import reactor.core.publisher.Mono;

/**
 * Updates that cannot go through {@code save()}: {@link Company} is a record whose {@code isNew()}
 * is always {@code true}, so {@code save()} would always INSERT.
 */
@FunctionalInterface
public interface CompanyRepositoryCustom {

  /**
   * Rewrites every mutable column of an existing company.
   *
   * @return the updated company, or empty when no row with this id exists
   */
  Mono<Company> update(Company company);
}
