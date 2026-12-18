import { describe, it, expect, vi, beforeEach } from "vitest";
import type { Mock } from "vitest";
import { mount, flushPromises } from "@vue/test-utils";
import { createRouter, createMemoryHistory } from "vue-router";
import { setActivePinia, createPinia } from "pinia";
import type { VacancyUpdateEvent } from "@/types/vacancy";

vi.mock("@/api/company", () => ({
  companyApi: {
    list: vi.fn(),
    getById: vi.fn(),
    getByName: vi.fn(),
    create: vi.fn(),
    update: vi.fn(),
    delete: vi.fn(),
  },
}));

vi.mock("@/api/vacancy", () => ({
  vacancyApi: {
    search: vi.fn(),
    skills: vi.fn(),
    getById: vi.fn(),
    subscribeUpdates: vi.fn(),
  },
}));

import Dashboard from "@/components/dashboard/Dashboard.vue";
import { companyApi } from "@/api/company";
import { vacancyApi } from "@/api/vacancy";
import { makeCompany, makeCompanySearchResponse, makeSearchResponse, makeUpdateEvent } from "../fixtures";

const mockCompanyList = vi.mocked(companyApi.list);
const mockedSearch = vi.mocked(vacancyApi.search);
const mockedSubscribe = vi.mocked(vacancyApi.subscribeUpdates);

const router = createRouter({
  history: createMemoryHistory(),
  routes: [
    { path: "/", component: Dashboard },
    { path: "/companies", component: { template: "<div />" } },
    { path: "/companies/:name", component: { template: "<div />" } },
    { path: "/vacancies/:id", component: { template: "<div />" } },
  ],
});

describe("Dashboard page", () => {
  let sseCallback: ((evt: VacancyUpdateEvent) => void) | null = null;
  let unsubscribeSpy: Mock<() => void>;

  beforeEach(() => {
    vi.clearAllMocks();
    setActivePinia(createPinia());
    sseCallback = null;
    unsubscribeSpy = vi.fn();
    mockCompanyList.mockResolvedValue(
      makeCompanySearchResponse(
        [makeCompany({ id: "c1", name: "Acme", scanStatus: "ACTIVE" })],
        { total: 1 },
      ),
    );
    mockedSearch.mockResolvedValue(makeSearchResponse([], { total: 0 }));
    mockedSubscribe.mockImplementation((cb) => {
      sseCallback = cb;
      return unsubscribeSpy;
    });
  });

  async function mountDashboard() {
    const wrapper = mount(Dashboard, { global: { plugins: [router] } });
    await router.isReady();
    await flushPromises();
    return wrapper;
  }

  it("loads companies and vacancies and shows their counters", async () => {
    const wrapper = await mountDashboard();

    expect(mockCompanyList).toHaveBeenCalled();
    expect(mockedSearch).toHaveBeenCalledWith({ pageSize: 0 });

    const text = wrapper.text();
    expect(text).toContain("Companies");
    expect(text).toContain("Vacancies");
    expect(text).toContain("Acme");
    expect(text).toContain("ACTIVE");
  });

  it("shows empty states when there is no data", async () => {
    mockCompanyList.mockResolvedValue(makeCompanySearchResponse());
    mockedSearch.mockResolvedValue(makeSearchResponse());

    const wrapper = await mountDashboard();

    expect(wrapper.text()).toContain("No companies yet");
    expect(wrapper.text()).toContain("Waiting for updates...");
  });

  it("shows the company API error in the companies panel", async () => {
    mockCompanyList.mockRejectedValue(new Error("DB is down"));

    const wrapper = await mountDashboard();

    expect(wrapper.text()).toContain("DB is down");
  });

  it("subscribes to live updates on mount and unsubscribes on unmount", async () => {
    const wrapper = await mountDashboard();

    expect(mockedSubscribe).toHaveBeenCalledTimes(1);
    expect(sseCallback).not.toBeNull();

    wrapper.unmount();
    expect(unsubscribeSpy).toHaveBeenCalledTimes(1);
  });

  it("renders incoming SSE events and clears them on demand", async () => {
    const wrapper = await mountDashboard();

    expect(wrapper.text()).toContain("Waiting for updates...");

    // Push two events through the captured SSE callback.
    sseCallback!(makeUpdateEvent({ id: "e1", eventType: "NEW", title: "Java Developer" }));
    sseCallback!(makeUpdateEvent({ id: "e2", eventType: "UPDATED", title: "Go Developer" }));
    await flushPromises();

    expect(wrapper.text()).toContain("NEW");
    expect(wrapper.text()).toContain("UPDATED");
    expect(wrapper.text()).toContain("Java Developer");
    expect(wrapper.text()).toContain("Go Developer");
    expect(wrapper.text()).not.toContain("Waiting for updates...");

    // The counter card must reflect the event count.
    const counterCard = wrapper
      .findAll("p.text-3xl")
      .find((p) => p.text() === "2");
    expect(counterCard).toBeDefined();

    const clearButton = wrapper.findAll("button").find((b) => b.text() === "Clear");
    expect(clearButton).toBeDefined();
    await clearButton!.trigger("click");
    await flushPromises();

    expect(wrapper.text()).toContain("Waiting for updates...");
  });

  it("links each company row to its company page", async () => {
    const wrapper = await mountDashboard();

    const link = wrapper
      .findAll("a")
      .find((a) => a.text().includes("Acme"));
    expect(link).toBeDefined();
    expect(link!.attributes("href")).toBe("/companies/Acme");
  });
});