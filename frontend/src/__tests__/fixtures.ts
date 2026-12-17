import type { Vacancy, SearchResponse, SkillFacet, VacancyUpdateEvent } from "@/types/vacancy";
import type { Company, CompanySearchResponse } from "@/types/company";
import type { Resume, ApplicationView, ApplicationHistory } from "@/types/application";

/**
 * Typed factory fixtures shared by the test suite.
 * Every factory returns a complete, type-checked object so tests no longer
 * need `as any` casts for partial literals.
 */

export function makeVacancy(overrides: Partial<Vacancy> = {}): Vacancy {
  return {
    id: "v1",
    sourceId: "src-1",
    sourceName: "rabota.by",
    title: "Java Developer",
    companyName: "Acme",
    companyWebsite: null,
    description: null,
    requirements: null,
    responsibilities: null,
    salaryMin: null,
    salaryMax: null,
    salaryCurrency: null,
    location: null,
    employmentType: null,
    experienceRequired: null,
    skills: [],
    postedAt: "2025-07-01T10:00:00",
    url: "https://rabota.by/vacancy/1",
    isActive: true,
    createdAt: "2025-07-01T10:00:00",
    updatedAt: "2025-07-01T10:00:00",
    ...overrides,
  };
}

export function makeSearchResponse(
  results: Vacancy[] = [],
  overrides: Partial<SearchResponse> = {},
): SearchResponse {
  return { total: results.length, results, page: 0, pageSize: 20, ...overrides };
}

export function makeSkillFacet(overrides: Partial<SkillFacet> = {}): SkillFacet {
  return { name: "java", count: 1, ...overrides };
}

export function makeUpdateEvent(overrides: Partial<VacancyUpdateEvent> = {}): VacancyUpdateEvent {
  return {
    id: "e1",
    vacancyId: "v1",
    title: "Java Developer",
    companyName: "Acme",
    postedAt: "2025-07-01T10:00:00",
    sourceName: "rabota.by",
    eventType: "NEW",
    sourceUrl: null,
    ...overrides,
  };
}

export function makeCompany(overrides: Partial<Company> = {}): Company {
  return {
    id: "c1",
    name: "Acme",
    careersUrl: "",
    websiteUrl: "",
    description: "",
    active: true,
    lastScanAt: null,
    scanStatus: "ACTIVE",
    scanError: null,
    createdAt: "2025-07-01T10:00:00",
    updatedAt: "2025-07-01T10:00:00",
    ...overrides,
  };
}

export function makeCompanySearchResponse(
  results: Company[] = [],
  overrides: Partial<CompanySearchResponse> = {},
): CompanySearchResponse {
  return { total: results.length, results, page: 0, pageSize: 20, ...overrides };
}

export function makeResume(overrides: Partial<Resume> = {}): Resume {
  return {
    id: "r1",
    userId: "default",
    fileName: "cv.pdf",
    filePath: "/storage/cv.pdf",
    content: null,
    createdAt: "2025-07-01T10:00:00",
    updatedAt: "2025-07-01T10:00:00",
    ...overrides,
  };
}

export function makeApplication(overrides: Partial<ApplicationView> = {}): ApplicationView {
  return {
    id: "a1",
    vacancyId: "v1",
    vacancyTitle: "Java Developer",
    companyName: "Acme",
    vacancyUrl: null,
    status: "DRAFT",
    coverLetter: null,
    sentAt: null,
    createdAt: "2025-07-01T10:00:00",
    ...overrides,
  };
}

export function makeApplicationHistory(
  overrides: Partial<ApplicationHistory> = {},
): ApplicationHistory {
  return {
    id: "h1",
    applicationId: "a1",
    coverLetter: "Dear hiring manager,",
    version: 1,
    createdAt: "2025-07-01T10:00:00",
    ...overrides,
  };
}
