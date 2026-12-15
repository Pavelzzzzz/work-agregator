import { describe, it, expect, vi, beforeEach } from "vitest";
import { mount, flushPromises } from "@vue/test-utils";
import { createRouter, createMemoryHistory } from "vue-router";
import { setActivePinia, createPinia } from "pinia";

vi.mock("@/api/company", () => ({
  companyApi: {
    list: vi.fn(),
    getById: vi.fn(),
    getByName: vi.fn(),
  },
}));

vi.mock("@/api/vacancy", () => ({
  vacancyApi: {
    getById: vi.fn(),
    search: vi.fn(),
  },
}));

import CompanyDetail from "@/components/companies/CompanyDetail.vue";
import { companyApi } from "@/api/company";
import { vacancyApi } from "@/api/vacancy";

const mockedGetByName = vi.mocked(companyApi.getByName);
const mockedSearch = vi.mocked(vacancyApi.search);

const router = createRouter({
  history: createMemoryHistory(),
  routes: [{ path: "/companies/:name", component: { template: "<div />" } }],
});

async function mountDetail(name: string) {
  router.push(`/companies/${encodeURIComponent(name)}`);
  await router.isReady();
  const wrapper = mount(CompanyDetail, {
    global: { plugins: [router] },
  });
  await flushPromises();
  return wrapper;
}

describe("CompanyDetail", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    setActivePinia(createPinia());
  });

  it("renders the company and its vacancies", async () => {
    mockedGetByName.mockResolvedValueOnce({
      id: "c1",
      name: "Acme",
      isActive: true,
      scanStatus: "ACTIVE",
    } as any);
    mockedSearch.mockResolvedValueOnce({
      total: 1,
      results: [
        {
          id: "v1",
          title: "Java Developer",
          companyName: "Acme",
          location: "Minsk",
          salaryMin: 100,
          salaryMax: 200,
          salaryCurrency: "USD",
          skills: ["java"],
          postedAt: "2025-07-01T10:00:00",
        },
      ],
      page: 0,
      pageSize: 100,
    } as any);

    const wrapper = await mountDetail("Acme");

    expect(wrapper.text()).toContain("Acme");
    expect(wrapper.text()).toContain("Java Developer");
    expect(mockedSearch).toHaveBeenCalledWith(
      expect.objectContaining({ companyName: "Acme" }),
    );
  });

  it("shows a message when the company has no vacancies", async () => {
    mockedGetByName.mockResolvedValueOnce({
      id: "c1",
      name: "Empty Corp",
      isActive: true,
      scanStatus: "ACTIVE",
    } as any);
    mockedSearch.mockResolvedValueOnce({
      total: 0,
      results: [],
      page: 0,
      pageSize: 100,
    } as any);

    const wrapper = await mountDetail("Empty Corp");

    expect(wrapper.text()).toContain("No vacancies found for this company.");
  });
});