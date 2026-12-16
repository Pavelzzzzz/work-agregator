import { describe, it, expect, vi, beforeEach } from "vitest";

vi.mock("@/api/client", () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
    delete: vi.fn(),
  },
  AI_TIMEOUT_MS: 180000,
}));

import apiClient, { AI_TIMEOUT_MS } from "@/api/client";
import { resumeApi } from "@/api/resume";
import { applicationApi } from "@/api/application";

const mockedGet = vi.mocked(apiClient.get);
const mockedPost = vi.mocked(apiClient.post);
const mockedDelete = vi.mocked(apiClient.delete);

describe("resumeApi", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("list fetches /resumes", async () => {
    const resumes = [{ id: "r1", fileName: "cv.pdf" }];
    mockedGet.mockResolvedValueOnce({ data: resumes });

    await expect(resumeApi.list()).resolves.toEqual(resumes);
    expect(mockedGet).toHaveBeenCalledWith("/resumes");
  });

  it("upload posts multipart form with removed JSON content-type", async () => {
    const resume = { id: "r1", fileName: "cv.pdf" };
    mockedPost.mockResolvedValueOnce({ data: resume });

    await expect(resumeApi.upload(new File(["pdf"], "cv.pdf"))).resolves.toEqual(resume);

    expect(mockedPost).toHaveBeenCalledTimes(1);
    const [url, body, config] = mockedPost.mock.calls[0];
    expect(url).toBe("/resumes");
    expect(body).toBeInstanceOf(FormData);
    expect((body as FormData).get("file")).toBeInstanceOf(File);
    expect(config).toEqual({ headers: { "Content-Type": false } });
  });

  it("remove deletes /resumes/:id", async () => {
    mockedDelete.mockResolvedValueOnce({});

    await resumeApi.remove("r1");

    expect(mockedDelete).toHaveBeenCalledWith("/resumes/r1");
  });
});

describe("applicationApi", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("generate posts vacancyId and resumeId", async () => {
    const application = { id: "a1", status: "DRAFT" };
    mockedPost.mockResolvedValueOnce({ data: application });

    await expect(applicationApi.generate("v1", "r1")).resolves.toEqual(application);
    expect(mockedPost).toHaveBeenCalledWith(
      "/applications/generate",
      { vacancyId: "v1", resumeId: "r1" },
      { timeout: AI_TIMEOUT_MS },
    );
  });

  it("list fetches /applications", async () => {
    const applications = [{ id: "a1" }];
    mockedGet.mockResolvedValueOnce({ data: applications });

    await expect(applicationApi.list()).resolves.toEqual(applications);
    expect(mockedGet).toHaveBeenCalledWith("/applications");
  });

  it("getById fetches a single application", async () => {
    const application = { id: "a1" };
    mockedGet.mockResolvedValueOnce({ data: application });

    await expect(applicationApi.getById("a1")).resolves.toEqual(application);
    expect(mockedGet).toHaveBeenCalledWith("/applications/a1");
  });

  it("markSent posts to /applications/:id/sent", async () => {
    const application = { id: "a1", status: "SENT" };
    mockedPost.mockResolvedValueOnce({ data: application });

    await expect(applicationApi.markSent("a1")).resolves.toEqual(application);
    expect(mockedPost).toHaveBeenCalledWith("/applications/a1/sent");
  });

  it("history fetches /applications/:id/history", async () => {
    const history = [{ id: "h1", version: 1 }];
    mockedGet.mockResolvedValueOnce({ data: history });

    await expect(applicationApi.history("a1")).resolves.toEqual(history);
    expect(mockedGet).toHaveBeenCalledWith("/applications/a1/history");
  });

  it("remove deletes /applications/:id", async () => {
    mockedDelete.mockResolvedValueOnce({});

    await applicationApi.remove("a1");

    expect(mockedDelete).toHaveBeenCalledWith("/applications/a1");
  });
});
