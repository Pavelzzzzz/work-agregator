package com.vacancyscout.controller;

import com.vacancyscout.dto.SearchResponse;
import com.vacancyscout.model.Company;
import com.vacancyscout.service.company.CompanyService;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/companies")
public class CompanyController {
  private final CompanyService companyService;

  public CompanyController(CompanyService companyService) {
    this.companyService = companyService;
  }

  @GetMapping
  public Mono<SearchResponse<Company>> list(
      @RequestParam(required = false) Integer page,
      @RequestParam(required = false) Integer pageSize) {
    int resolvedPage = page != null ? page : 0;
    int resolvedPageSize = pageSize != null ? pageSize : 20;
    return companyService.list(resolvedPage, resolvedPageSize);
  }

  @GetMapping("/by-name")
  public Mono<Company> getByName(@RequestParam String name) {
    return companyService
        .getByName(name)
        .switchIfEmpty(
            Mono.error(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Company not found: " + name)));
  }

  @GetMapping("/{id}")
  public Mono<Company> get(@PathVariable UUID id) {
    return companyService
        .getById(id)
        .switchIfEmpty(
            Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Company not found")));
  }

  @PostMapping
  public Mono<Company> create(@RequestBody Company company) {
    return companyService.create(company);
  }

  @PutMapping("/{id}")
  public Mono<Company> update(@PathVariable UUID id, @RequestBody Company company) {
    return companyService.update(id, company);
  }

  @DeleteMapping("/{id}")
  public Mono<Void> delete(@PathVariable UUID id) {
    return companyService.delete(id);
  }
}
