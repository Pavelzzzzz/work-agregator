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

import VacancyList from "@/components/vacancies/VacancyList.vue";
import { vacancyApi } from "@/api/vacancy";
import { makeVacancy, makeSearchResponse, makeSkillFacet } from "../fixtures";

const mockedSearch = vi.mocked(vacancyApi.search);
const mockedSkills = vi.mocked(vacancyApi.skills);

const router = createRouter({
  history: createMemoryHistory(),
  routes: [
    { path: "/", component: { template: "<div />" } },
    { path: "/vacancies/:id", component: { template: "<div />" } },
  ],
});

async function mountPage() {
  const wrapper = mount(VacancyList, {
    global: { plugins: [router] },
  });
  await router.isReady();
  await flushPromises();
  return wrapper;
}

/** All interactive controls of the filter bar, addressed by placeholder. */
function control(wrapper: VueWrapper<any>, placeholder: string) {
  const el = wrapper.find(`input[placeholder="${placeholder}"]`);
  expect(el.exists(), `control "${placeholder}" must be rendered`).toBe(true);
  expect((el.element as HTMLInputElement).disabled).toBe(false);
  return el;
}

describe("VacancyList page", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    setActivePinia(createPinia());
    mockedSearch.mockResolvedValue(makeSearchResponse());
    mockedSkills.mockResolvedValue([
      makeSkillFacet({ name: "Java", count: 45 }),
      makeSkillFacet({ name: "Go", count: 70 }),
    ]);
  });

  it("loads skill options and runs the initial search on mount", async () => {
    await mountPage();

    expect(mockedSkills).toHaveBeenCalled();
    expect(mockedSearch).toHaveBeenCalledTimes(1);
    expect(mockedSearch).toHaveBeenCalledWith({
      query: undefined,
      location: undefined,
      employmentType: undefined,
      remoteOnly: undefined,
      minSalary: undefined,
      maxSalary: undefined,
      skills: undefined,
    });
  });

  it("renders every filter control of the bar as enabled", async () => {
    const wrapper = await mountPage();

    control(wrapper, "Search vacancies...");
    control(wrapper, "Region / city");
    control(wrapper, "Salary min");
    control(wrapper, "Salary max");
    expect(wrapper.find("select").exists()).toBe(true);
    expect(wrapper.find('input[type="checkbox"]').exists()).toBe(true);
    expect(wrapper.find('[data-testid="skill-multiselect-toggle"]').exists()).toBe(true);
    expect(
      wrapper
        .findAll("button")
        .find((b) => b.text() === "Search")
        ?.attributes("disabled"),
    ).toBeUndefined();
  });

  it("renders no full-viewport click-blocking overlay while the skill dropdown is closed", async () => {
    // Regression: an always-mounted `fixed inset-0` backdrop of SkillMultiSelect
    // intercepted clicks on every control of the page.
    const wrapper = await mountPage();

    expect(wrapper.findAll(".fixed")).toHaveLength(0);
    expect(wrapper.find('[data-testid="skill-multiselect-backdrop"]').exists()).toBe(false);
  });

  it("sends all typed filters to the API when Search is clicked", async () => {
    const wrapper = await mountPage();
    mockedSearch.mockClear();

    await control(wrapper, "Search vacancies...").setValue("java");
    await control(wrapper, "Region / city").setValue("Minsk");
    await control(wrapper, "Salary min").setValue("1000");
    await control(wrapper, "Salary max").setValue("5000");
    await wrapper.find("select").setValue("FULL_TIME");
    await wrapper.find('input[type="checkbox"]').setValue(true);
    await wrapper
      .findAll("button")
      .find((b) => b.text() === "Search")!
      .trigger("click");
    await flushPromises();

    expect(mockedSearch).toHaveBeenCalledTimes(1);
    expect(mockedSearch).toHaveBeenCalledWith(
      expect.objectContaining({
        query: "java",
        location: "Minsk",
        employmentType: "FULL_TIME",
        remoteOnly: true,
        skills: undefined,
      }),
    );
    const filters = mockedSearch.mock.calls[0]![0] as Record<string, unknown>;
    expect(String(filters["minSalary"])).toBe("1000");
    expect(String(filters["maxSalary"])).toBe("5000");
  });

  it("triggers a search when Enter is pressed in the query or location field", async () => {
    const wrapper = await mountPage();
    mockedSearch.mockClear();

    await control(wrapper, "Search vacancies...").setValue("kotlin");
    await control(wrapper, "Search vacancies...").trigger("keyup.enter");
    await flushPromises();
    expect(mockedSearch).toHaveBeenCalledWith(expect.objectContaining({ query: "kotlin" }));

    mockedSearch.mockClear();
    await control(wrapper, "Region / city").setValue("Brest");
    await control(wrapper, "Region / city").trigger("keyup.enter");
    await flushPromises();
    expect(mockedSearch).toHaveBeenCalledWith(expect.objectContaining({ location: "Brest" }));
  });

  it("passes selected skills to the search filters", async () => {
    const wrapper = await mountPage();
    mockedSearch.mockClear();

    await wrapper.find('[data-testid="skill-multiselect-toggle"]').trigger("click");
    const javaCheckbox = wrapper
      .findAll("label")
      .find((l) => l.text().includes("Java"))!
      .find('input[type="checkbox"]');
    await javaCheckbox.setValue(true);
    await wrapper
      .findAll("button")
      .find((b) => b.text() === "Search")!
      .trigger("click");
    await flushPromises();

    expect(mockedSearch).toHaveBeenCalledWith(expect.objectContaining({ skills: ["Java"] }));
  });

  it("renders the total counter and a card per result", async () => {
    mockedSearch.mockResolvedValue(
      makeSearchResponse(
        [
          makeVacancy({ id: "v1", title: "Java Developer" }),
          makeVacancy({ id: "v2", title: "Go Developer" }),
        ],
        { total: 137 },
      ),
    );

    const wrapper = await mountPage();

    expect(wrapper.text()).toContain("137 vacancies found");
    expect(wrapper.text()).toContain("Java Developer");
    expect(wrapper.text()).toContain("Go Developer");
    expect(wrapper.findAll("a")).toHaveLength(2);
  });

  it("shows an empty-state message when there are no results", async () => {
    const wrapper = await mountPage();

    expect(wrapper.text()).toContain("No vacancies found");
  });

  it("shows the API error message when the search fails", async () => {
    mockedSearch.mockRejectedValue(new Error("Backend is down"));

    const wrapper = await mountPage();

    expect(wrapper.text()).toContain("Backend is down");
    expect(wrapper.text()).not.toContain("vacancies found");
  });

  it("shows a spinner while the search is in flight", async () => {
    mockedSearch.mockReturnValue(new Promise(() => undefined));

    const wrapper = mount(VacancyList, { global: { plugins: [router] } });
    await flushPromises();

    // Spinner renders a spinning border div; it must disappear once results land.
    expect(wrapper.find(".animate-spin").exists()).toBe(true);
  });
});
