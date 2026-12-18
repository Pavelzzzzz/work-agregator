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

import CoverLetterGenerator from "@/components/vacancies/CoverLetterGenerator.vue";
import { useApplicationStore } from "@/stores/application";
import { applicationApi } from "@/api/application";
import { resumeApi } from "@/api/resume";
import { makeApplication, makeResume } from "../fixtures";

const mockGenerate = vi.mocked(applicationApi.generate);
const mockListApplications = vi.mocked(applicationApi.list);
const mockResumeList = vi.mocked(resumeApi.list);

const router = createRouter({
  history: createMemoryHistory(),
  routes: [
    { path: "/applications", component: { template: "<div />" } },
    { path: "/", component: { template: "<div />" } },
  ],
});

/** Mount the generator with a pre-populated application store. */
async function mountGenerator(
  opts: { resumes?: number; applications?: ReturnType<typeof makeApplication>[] } = {},
) {
  const store = useApplicationStore();
  mockResumeList.mockResolvedValue(
    Array.from({ length: opts.resumes ?? 0 }, (_, i) =>
      makeResume({ id: `r${i + 1}`, fileName: `cv${i + 1}.pdf` }),
    ),
  );
  mockListApplications.mockResolvedValue(opts.applications ?? []);
  await store.loadResumes();
  await store.loadApplications();

  const wrapper = mount(CoverLetterGenerator, {
    props: { vacancyId: "v1" },
    global: { plugins: [router] },
  });
  await flushPromises();
  return wrapper;
}

describe("CoverLetterGenerator", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    setActivePinia(createPinia());
    mockGenerate.mockResolvedValue(
      makeApplication({ id: "a1", vacancyId: "v1", coverLetter: "Dear hiring manager," }),
    );
  });

  it("prompts to upload a resume when there are none", async () => {
    const wrapper = await mountGenerator();

    expect(wrapper.text()).toContain("Upload a resume");
    const link = wrapper.findAll("a").find((a) => a.text() === "Applications");
    expect(link).toBeDefined();
    expect(link!.attributes("href")).toBe("/applications");
    expect(wrapper.find("select").exists()).toBe(false);
  });

  it("generates a letter for the selected resume and shows it", async () => {
    const wrapper = await mountGenerator({ resumes: 2 });

    const select = wrapper.find("select");
    expect(select.exists()).toBe(true);
    expect(select.findAll("option")).toHaveLength(2);

    await select.setValue("r2");
    const generateButton = wrapper.findAll("button").find((b) => b.text() === "Generate");
    expect(generateButton).toBeDefined();
    await generateButton!.trigger("click");
    await flushPromises();

    expect(mockGenerate).toHaveBeenCalledWith("v1", "r2");
    expect(wrapper.find("pre").text()).toBe("Dear hiring manager,");
  });

  it("does nothing when Generate is clicked without a selected resume", async () => {
    const wrapper = await mountGenerator({ resumes: 1 });

    // Deselect by choosing the empty value is not possible here; the component
    // guards against an empty selection, so verify the guard via direct click
    // before any selection is made.
    const fresh = mount(CoverLetterGenerator, {
      props: { vacancyId: "v1" },
      global: { plugins: [router] },
    });
    await flushPromises();
    const button = fresh.findAll("button").find((b) => b.text() === "Generate");
    expect(button).toBeDefined();
    await button!.trigger("click");
    await flushPromises();
    expect(mockGenerate).not.toHaveBeenCalled();
    expect(wrapper.text()).not.toContain("Dear hiring manager,");
  });

  it("shows a Regenerate button and an applications link for an existing application", async () => {
    const wrapper = await mountGenerator({
      resumes: 1,
      applications: [makeApplication({ id: "a1", vacancyId: "v1" })],
    });

    const button = wrapper.findAll("button").find((b) => b.text() === "Regenerate");
    expect(button).toBeDefined();
    const link = wrapper.findAll("a").find((a) => a.text().startsWith("View in Applications"));
    expect(link).toBeDefined();
    expect(link!.attributes("href")).toBe("/applications");
  });

  it("does not show the Regenerate label for an application of another vacancy", async () => {
    const wrapper = await mountGenerator({
      resumes: 1,
      applications: [makeApplication({ id: "a1", vacancyId: "other" })],
    });

    const button = wrapper.findAll("button").find((b) => b.text() === "Generate");
    expect(button).toBeDefined();
    expect(wrapper.findAll("a").find((a) => a.text().startsWith("View in Applications"))).toBe(
      undefined,
    );
  });

  it("shows the error when generation fails", async () => {
    mockGenerate.mockRejectedValue(new Error("AI service unavailable"));

    const wrapper = await mountGenerator({ resumes: 1 });

    await wrapper.find("select").setValue("r1");
    const button = wrapper.findAll("button").find((b) => b.text() === "Generate");
    await button!.trigger("click");
    await flushPromises();

    expect(mockGenerate).toHaveBeenCalledWith("v1", "r1");
    expect(wrapper.text()).toContain("AI service unavailable");
  });

  it("disables the button and shows 'Generating…' while a letter is in flight", async () => {
    let rejectGeneration: (e: Error) => void = () => undefined;
    mockGenerate.mockReturnValue(
      new Promise((_, reject) => {
        rejectGeneration = reject;
      }),
    );

    const wrapper = await mountGenerator({ resumes: 1 });

    await wrapper.find("select").setValue("r1");
    const button = wrapper.findAll("button").find((b) => b.text() === "Generate");
    expect(button!.attributes("disabled")).toBeUndefined();

    const click = button!.trigger("click");
    await flushPromises();

    const busyButton = wrapper.findAll("button").find((b) => b.text() === "Generating…");
    expect(busyButton).toBeDefined();
    expect(busyButton!.attributes("disabled")).toBeDefined();

    rejectGeneration(new Error("timeout"));
    await click;
    await flushPromises();
    expect(wrapper.text()).toContain("timeout");
  });
});
