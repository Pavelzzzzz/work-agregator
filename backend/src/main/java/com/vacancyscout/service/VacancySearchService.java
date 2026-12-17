package com.vacancyscout.service;

import com.vacancyscout.dto.SearchFilters;
import com.vacancyscout.dto.SearchResponse;
import com.vacancyscout.dto.SkillFacet;
import com.vacancyscout.model.Vacancy;
import com.vacancyscout.repository.VacancyRepository;
import com.vacancyscout.support.Pages;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class VacancySearchService {

  private final VacancyRepository vacancyRepository;

  public VacancySearchService(VacancyRepository vacancyRepository) {
    this.vacancyRepository = vacancyRepository;
  }

  public Mono<SearchResponse<Vacancy>> search(SearchFilters filters) {
    int page = Pages.page(filters.page());
    int pageSize = Pages.pageSize(filters.pageSize());

    Mono<Long> count = vacancyRepository.countAll(filters);
    var results = vacancyRepository.searchAll(filters, page, pageSize).collectList();

    return Mono.zip(count, results)
        .map(tuple -> new SearchResponse<>(tuple.getT1(), tuple.getT2(), page, pageSize));
  }

  public Mono<Vacancy> findById(UUID id) {
    return vacancyRepository.findById(id);
  }

  public Mono<List<SkillFacet>> skills() {
    return vacancyRepository.distinctSkills();
  }
}
