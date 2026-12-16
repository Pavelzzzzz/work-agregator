import { describe, it, expect, vi, beforeEach } from "vitest";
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

import { useApplicationStore } from "@/stores/application";
import { applicationApi } from "@/api/application";
import { resumeApi } from "@/api/resume";

const mockedList = vi.mocked(applicationApi.list);
const mockGenerate = vi.mocked(applicationApi.generate);
const mockMarkSent = vi.mocked(applicationApi.markSent);
const mockRemove = vi.mocked(applicationApi.remove);
const mockHistory = vi.mocked(applicationApi.history);
const mockResumeList = vi.mocked(resumeApi.list);
const mockResumeUpload = vi.mocked(resumeApi.upload);
const mockResumeRemove = vi.mocked(resumeApi.remove);

describe("application store", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    setActivePinia(createPinia());
  });

  describe("loadResumes", () => {
    it("sets resumes on success", async () => {
      const resumes = [{ id: "r1", fileName: "cv.pdf" }];
      mockResumeList.mockResolvedValueOnce(resumes as any);

      const store = useApplicationStore();
      await store.loadResumes();

      expect(store.resumes).toEqual(resumes);
      expect(store.error).toBeNull();
    });

    it("resets resumes on failure", async () => {
      mockResumeList.mockRejectedValueOnce(new Error("boom"));

      const store = useApplicationStore();
      await store.loadResumes();

      expect(store.resumes).toEqual([]);
      expect(store.error).toBeNull();
    });
  });

  describe("uploadResume", () => {
    it("uploads and refreshes the resume list", async () => {
      mockResumeUpload.mockResolvedValueOnce({ id: "r1" } as any);
      mockResumeList.mockResolvedValueOnce([{ id: "r1" }] as any);

      const store = useApplicationStore();
      const promise = store.uploadResume(new File(["pdf"], "cv.pdf"));

      expect(store.uploading).toBe(true);
      await expect(promise).resolves.toBe(true);
      expect(store.uploading).toBe(false);
      expect(store.resumes).toEqual([{ id: "r1" }]);
    });

    it("sets error on failure", async () => {
      mockResumeUpload.mockRejectedValueOnce(new Error("Bad PDF"));

      const store = useApplicationStore();
      await expect(store.uploadResume(new File(["x"], "cv.pdf"))).resolves.toBe(false);
      expect(store.error).toBe("Bad PDF");
      expect(store.uploading).toBe(false);
    });
  });

  describe("deleteResume", () => {
    it("removes the resume from the list", async () => {
      mockResumeList.mockResolvedValueOnce([{ id: "r1" }, { id: "r2" }] as any);
      mockResumeRemove.mockResolvedValueOnce(undefined as any);

      const store = useApplicationStore();
      await store.loadResumes();
      await store.deleteResume("r1");

      expect(mockResumeRemove).toHaveBeenCalledWith("r1");
      expect(store.resumes).toEqual([{ id: "r2" }]);
    });

    it("sets error on failure", async () => {
      mockResumeRemove.mockRejectedValueOnce(new Error("gone"));

      const store = useApplicationStore();
      await store.deleteResume("r1");

      expect(store.error).toBe("gone");
    });
  });

  describe("loadApplications", () => {
    it("sets applications and loading flags", async () => {
      const applications = [{ id: "a1", status: "DRAFT" }];
      mockedList.mockResolvedValueOnce(applications as any);

      const store = useApplicationStore();
      const promise = store.loadApplications();
      expect(store.loading).toBe(true);
      await promise;

      expect(store.applications).toEqual(applications);
      expect(store.loading).toBe(false);
      expect(store.error).toBeNull();
    });

    it("sets error on failure", async () => {
      mockedList.mockRejectedValueOnce(new Error("Server down"));

      const store = useApplicationStore();
      await store.loadApplications();

      expect(store.error).toBe("Server down");
      expect(store.loading).toBe(false);
    });
  });

  describe("generate", () => {
    it("returns the application and refreshes the list", async () => {
      const application = { id: "a1", status: "DRAFT" };
      mockGenerate.mockResolvedValueOnce(application as any);
      mockedList.mockResolvedValueOnce([application] as any);

      const store = useApplicationStore();
      const result = await store.generate("v1", "r1");

      expect(mockGenerate).toHaveBeenCalledWith("v1", "r1");
      expect(result).toEqual(application);
      expect(store.applications).toEqual([application]);
      expect(store.generating).toBe(false);
      expect(store.error).toBeNull();
    });

    it("returns null and sets error on failure", async () => {
      mockGenerate.mockRejectedValueOnce(new Error("LM Studio down"));

      const store = useApplicationStore();
      const result = await store.generate("v1", "r1");

      expect(result).toBeNull();
      expect(store.error).toBe("LM Studio down");
      expect(store.generating).toBe(false);
    });
  });

  describe("markSent", () => {
    it("replaces the application in the list", async () => {
      mockedList.mockResolvedValueOnce([
        { id: "a1", status: "DRAFT" },
        { id: "a2", status: "DRAFT" },
      ] as any);
      mockMarkSent.mockResolvedValueOnce({ id: "a1", status: "SENT" } as any);

      const store = useApplicationStore();
      await store.loadApplications();
      await store.markSent("a1");

      expect(mockMarkSent).toHaveBeenCalledWith("a1");
      expect(store.applications).toEqual([
        { id: "a1", status: "SENT" },
        { id: "a2", status: "DRAFT" },
      ]);
      expect(store.error).toBeNull();
    });

    it("sets error on failure", async () => {
      mockMarkSent.mockRejectedValueOnce(new Error("nope"));

      const store = useApplicationStore();
      await store.markSent("a1");

      expect(store.error).toBe("nope");
    });
  });

  describe("deleteApplication", () => {
    it("removes the application from the list", async () => {
      mockedList.mockResolvedValueOnce([
        { id: "a1", status: "DRAFT" },
        { id: "a2", status: "SENT" },
      ] as any);
      mockRemove.mockResolvedValueOnce(undefined as any);

      const store = useApplicationStore();
      await store.loadApplications();
      await store.deleteApplication("a1");

      expect(mockRemove).toHaveBeenCalledWith("a1");
      expect(store.applications).toEqual([{ id: "a2", status: "SENT" }]);
      expect(store.error).toBeNull();
    });

    it("sets error on failure", async () => {
      mockRemove.mockRejectedValueOnce(new Error("gone"));

      const store = useApplicationStore();
      await store.deleteApplication("a1");

      expect(store.error).toBe("gone");
    });
  });

  describe("history", () => {
    it("loads and clears history", async () => {
      const history = [{ id: "h1", version: 1 }];
      mockHistory.mockResolvedValueOnce(history as any);

      const store = useApplicationStore();
      await store.loadHistory("a1");
      expect(store.history).toEqual(history);
      expect(store.error).toBeNull();

      store.clearHistory();
      expect(store.history).toEqual([]);
    });

    it("sets error on failure", async () => {
      mockHistory.mockRejectedValueOnce(new Error("fail"));

      const store = useApplicationStore();
      await store.loadHistory("a1");

      expect(store.error).toBe("fail");
    });
  });
});
