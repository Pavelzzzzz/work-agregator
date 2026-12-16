import { describe, it, expect, vi, beforeEach } from "vitest";
import { mount, flushPromises } from "@vue/test-utils";
import { createRouter, createMemoryHistory } from "vue-router";
import { setActivePinia, createPinia } from "pinia";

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

import Applications from "@/components/applications/Applications.vue";
import { applicationApi } from "@/api/application";
import { resumeApi } from "@/api/resume";

const mockedList = vi.mocked(applicationApi.list);
const mockMarkSent = vi.mocked(applicationApi.markSent);
const mockRemove = vi.mocked(applicationApi.remove);
const mockHistory = vi.mocked(applicationApi.history);
const mockResumeList = vi.mocked(resumeApi.list);

const router = createRouter({
  history: createMemoryHistory(),
  routes: [
    { path: "/", component: { template: "<div />" } },
    { path: "/vacancies/:id", component: { template: "<div />" } },
  ],
});

async function mountPage() {
  const wrapper = mount(Applications, {
    global: { plugins: [router] },
  });
  await router.isReady();
  await flushPromises();
  return wrapper;
}

describe("Applications page", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    setActivePinia(createPinia());
    mockResumeList.mockResolvedValue([]);
    mockedList.mockResolvedValue([]);
  });

  it("shows empty states when there is no data", async () => {
    const wrapper = await mountPage();

    expect(wrapper.text()).toContain("No resumes uploaded yet.");
    expect(wrapper.text()).toContain("No applications yet.");
  });

  it("renders uploaded resumes", async () => {
    mockResumeList.mockResolvedValue([
      { id: "r1", fileName: "cv.pdf", createdAt: "2026-12-01T10:00:00" },
    ] as any);

    const wrapper = await mountPage();

    expect(wrapper.text()).toContain("cv.pdf");
    expect(wrapper.text()).not.toContain("No resumes uploaded yet.");
  });

  it("renders applications with a mark-as-sent button only for drafts", async () => {
    mockedList.mockResolvedValue([
      { id: "a1", vacancyId: "v1", vacancyTitle: "Java Dev", status: "DRAFT" },
      { id: "a2", vacancyId: "v2", vacancyTitle: "Go Dev", status: "SENT" },
    ] as any);

    const wrapper = await mountPage();

    expect(wrapper.text()).toContain("Java Dev");
    expect(wrapper.text()).toContain("Go Dev");
    expect(wrapper.text()).toContain("DRAFT");
    expect(wrapper.text()).toContain("SENT");

    const sentButtons = wrapper.findAll("button").filter((b) => b.text() === "Mark as sent");
    expect(sentButtons).toHaveLength(1);
  });

  it("marks an application as sent when the button is clicked", async () => {
    mockedList.mockResolvedValue([{ id: "a1", vacancyTitle: "Java Dev", status: "DRAFT" }] as any);
    mockMarkSent.mockResolvedValue({ id: "a1", vacancyTitle: "Java Dev", status: "SENT" } as any);

    const wrapper = await mountPage();
    const button = wrapper.findAll("button").find((b) => b.text() === "Mark as sent");
    await button!.trigger("click");
    await flushPromises();

    expect(mockMarkSent).toHaveBeenCalledWith("a1");
    expect(wrapper.text()).toContain("SENT");
    expect(wrapper.findAll("button").filter((b) => b.text() === "Mark as sent")).toHaveLength(0);
  });

  it("deletes an application when the delete button is clicked", async () => {
    mockedList.mockResolvedValue([
      { id: "a1", vacancyTitle: "Java Dev", status: "DRAFT" },
      { id: "a2", vacancyTitle: "Go Dev", status: "SENT" },
    ] as any);
    mockRemove.mockResolvedValue(undefined as any);

    const wrapper = await mountPage();
    const deleteButtons = wrapper.findAll("button").filter((b) => b.text() === "Delete");
    expect(deleteButtons).toHaveLength(2);
    await deleteButtons[0]!.trigger("click");
    await flushPromises();

    expect(mockRemove).toHaveBeenCalledWith("a1");
    expect(wrapper.text()).toContain("Go Dev");
    expect(wrapper.findAll("button").filter((b) => b.text() === "Delete")).toHaveLength(1);
  });

  it("toggles cover-letter history", async () => {
    mockedList.mockResolvedValue([{ id: "a1", vacancyTitle: "Java Dev", status: "DRAFT" }] as any);
    mockHistory.mockResolvedValue([{ id: "h1", version: 2, coverLetter: "Hello" }] as any);

    const wrapper = await mountPage();
    const button = wrapper.findAll("button").find((b) => b.text() === "Show history");
    await button!.trigger("click");
    await flushPromises();

    expect(mockHistory).toHaveBeenCalledWith("a1");
    expect(wrapper.text()).toContain("v2");
    expect(wrapper.text()).toContain("Hello");

    const hide = wrapper.findAll("button").find((b) => b.text() === "Hide history");
    await hide!.trigger("click");
    await flushPromises();

    expect(wrapper.text()).not.toContain("Hide history");
  });
});
