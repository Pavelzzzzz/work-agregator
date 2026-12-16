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

import CompanyList from "@/components/companies/CompanyList.vue";
import { companyApi } from "@/api/company";

const mockedList = vi.mocked(companyApi.list);

const router = createRouter({
  history: createMemoryHistory(),
  routes: [{ path: "/companies/:name", component: { template: "<div />" } }],
});

function pageResponse(total: number, page: number, pageSize: number) {
  const start = page * pageSize;
  return {
    total,
    results: Array.from({ length: Math.min(pageSize, total - start) }, (_, i) => ({
      id: `c${start + i + 1}`,
      name: `Company ${start + i + 1}`,
      description: `Desc ${start + i + 1}`,
      isActive: true,
      scanStatus: "ACTIVE",
    })),
    page,
    pageSize,
  } as any;
}

async function mountList() {
  const wrapper = mount(CompanyList, {
    global: { plugins: [router] },
  });
  await flushPromises();
  return wrapper;
}

describe("CompanyList", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    setActivePinia(createPinia());
  });

  it("renders fetched companies and the pagination counter", async () => {
    mockedList.mockResolvedValueOnce(pageResponse(45, 0, 20));

    const wrapper = await mountList();

    expect(mockedList).toHaveBeenCalledWith(0, 20);
    expect(wrapper.text()).toContain("Company 1");
    expect(wrapper.text()).toContain("Company 20");
    expect(wrapper.text()).toContain("Showing 1–20 of 45");
  });

  it("disables Previous on the first page and enables Next when more pages exist", async () => {
    mockedList.mockResolvedValueOnce(pageResponse(45, 0, 20));

    const wrapper = await mountList();
    const buttons = wrapper.findAll("button");

    expect(buttons).toHaveLength(2);
    expect((buttons[0].element as HTMLButtonElement).disabled).toBe(true);
    expect((buttons[1].element as HTMLButtonElement).disabled).toBe(false);
  });

  it("loads the next page when Next is clicked", async () => {
    mockedList.mockResolvedValueOnce(pageResponse(45, 0, 20));
    mockedList.mockResolvedValueOnce(pageResponse(45, 1, 20));

    const wrapper = await mountList();
    await wrapper.findAll("button")[1].trigger("click");
    await flushPromises();

    expect(mockedList).toHaveBeenLastCalledWith(1, 20);
    expect(wrapper.text()).toContain("Company 21");
  });

  it("hides pagination when there are no companies", async () => {
    mockedList.mockResolvedValueOnce(pageResponse(0, 0, 20));

    const wrapper = await mountList();

    expect(wrapper.text()).toContain("No companies found.");
    expect(wrapper.findAll("button")).toHaveLength(0);
  });
});
