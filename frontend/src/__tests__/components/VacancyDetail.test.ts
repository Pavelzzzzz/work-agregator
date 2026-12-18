import { describe, it, expect, vi, beforeEach } from "vitest";
import { mount, flushPromises, type VueWrapper } from "@vue/test-utils";
import { createRouter, createMemoryHistory } from "vue-router";
import { setActivePinia, createPinia } from "pinia";

vi.mock("@/api/vacancy", () => ({
  vacancyApi: {
    search: vi.fn(),
    skills: vi.fn(),
    getById: vi.fn(),
    subscribeUpdates: vi.fn(),
  },
}));

vi.mock("@/api/application", () => ({
  applicationApi: {
    generate: vi.fn(),
    list: vi.fn(),
    getById: vi.fn(),
    markSent: vi.fn(),
    remove: vi.fn(),
    history: vi.fn(),
  },
}));

vi.mock("@/api/resume", () => ({
  resumeApi: {
    list: vi.fn(),
    upload: vi.fn(),
    remove: vi.fn(),
  },
}));

import VacancyDetail from "@/components/vacancies/VacancyDetail.vue";
import { vacancyApi } from "@/api/vacancy";
import { applicationApi } from "@/api/application";
import { resumeApi } from "@/api/resume";
import { makeVacancy, makeResume } from "../fixtures";

const mockedGetById = vi.mocked(vacancyApi.getById);
const mockedList = vi.mocked(applicationApi.list);
const mockResumeList = vi.mocked(resumeApi.list);

const router = createRouter({
  history: createMemoryHistory(),
  routes: [
    { path: "/vacancies", component: { template: "<div />" } },
    { path: "/vacancies/:id", component: VacancyDetail },
    { path: "/companies/:name", component: { template: "<div />" } },
    { path: "/applications", component: { template: "<div />" } },
  ],
});

async function mountPage(path: string): Promise<VueWrapper<any>> {
  // Navigate first so the component's onMounted sees the real route params.
  await router.push(path);
  await router.isReady();
  const wrapper = mount(VacancyDetail, {
    global: { plugins: [router] },
  });
  await flushPromises();
  return wrapper;
}

describe("VacancyDetail page", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    setActivePinia(createPinia());
    mockedGetById.mockResolvedValue(makeVacancy());
    mockedList.mockResolvedValue([]);
    mockResumeList.mockResolvedValue([]);
  });

  it("loads the vacancy by the route id and renders its core fields", async () => {
    mockedGetById.mockResolvedValue(
      makeVacancy({
        id: "v42",
        title: "Senior Kotlin Engineer",
        companyName: "EPAM",
        location: "Minsk",
        employmentType: "FULL_TIME",
        experienceRequired: "3+ years",
        salaryMin: 2000,
        salaryMax: 4000,
        salaryCurrency: "USD",
        skills: ["Kotlin", "Spring"],
      }),
    );

    const wrapper = await mountPage("/vacancies/v42");

    expect(mockedGetById).toHaveBeenCalledWith("v42");
    expect(wrapper.text()).toContain("Senior Kotlin Engineer");
    expect(wrapper.text()).toContain("EPAM");
    expect(wrapper.text()).toContain("FULL_TIME");
    expect(wrapper.text()).toContain("Minsk");
    expect(wrapper.text()).toContain("3+ years");
    expect(wrapper.text()).toContain("Kotlin");
    expect(wrapper.text()).toContain("Spring");
    expect(wrapper.text()).toContain("rabota.by");
  });

  it("formats the salary range with the currency", async () => {
    mockedGetById.mockResolvedValue(
      makeVacancy({ salaryMin: 2000, salaryMax: 4000, salaryCurrency: "USD" }),
    );

    const wrapper = await mountPage("/vacancies/v1");

    expect(wrapper.text()).toContain("2,000–4,000 USD");
  });

  it("shows the Remote badge when the vacancy has no location", async () => {
    mockedGetById.mockResolvedValue(makeVacancy({ location: null }));

    const wrapper = await mountPage("/vacancies/v1");

    expect(wrapper.text()).toContain("Remote");
  });

  it("links the company name to the company page", async () => {
    mockedGetById.mockResolvedValue(makeVacancy({ companyName: "Acme Corp" }));

    const wrapper = await mountPage("/vacancies/v1");

    const link = wrapper.findAll("a").find((a) => a.text() === "Acme Corp");
    expect(link).toBeDefined();
    expect(link!.attributes("href")).toBe("/companies/Acme%20Corp");
  });

  it("links out to the source when the vacancy has a url", async () => {
    mockedGetById.mockResolvedValue(makeVacancy({ url: "https://rabota.by/vacancy/7" }));

    const wrapper = await mountPage("/vacancies/v1");

    const external = wrapper
      .findAll("a")
      .find((a) => a.attributes("href") === "https://rabota.by/vacancy/7");
    expect(external).toBeDefined();
    expect(external!.attributes("target")).toBe("_blank");
  });

  it("shows a spinner while the vacancy is loading", async () => {
    mockedGetById.mockReturnValue(new Promise(() => undefined));

    const wrapper = await mountPage("/vacancies/v1");

    expect(wrapper.find(".animate-spin").exists()).toBe(true);
  });

  it("shows the API error message when loading fails", async () => {
    mockedGetById.mockRejectedValue(new Error("Vacancy not found"));

    const wrapper = await mountPage("/vacancies/v1");

    expect(wrapper.text()).toContain("Vacancy not found");
  });

  it("renders the cover-letter generator once a resume exists", async () => {
    mockResumeList.mockResolvedValue([makeResume({ id: "r1", fileName: "cv.pdf" })]);

    const wrapper = await mountPage("/vacancies/v1");

    expect(wrapper.text()).toContain("AI cover letter");
    expect(wrapper.find("select").exists()).toBe(true);
    expect(wrapper.findAll("button").find((b) => b.text() === "Generate")).toBeDefined();
  });
});
