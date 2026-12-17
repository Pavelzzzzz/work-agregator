import { defineStore } from "pinia";
import { ref } from "vue";
import { applicationApi } from "@/api/application";
import { resumeApi } from "@/api/resume";
import { createRequestState, runRequest, toErrorMessage } from "@/stores/request";
import type { ApplicationView, ApplicationHistory, Resume } from "@/types/application";

export const useApplicationStore = defineStore("application", () => {
  const resumes = ref<Resume[]>([]);
  const applications = ref<ApplicationView[]>([]);
  const history = ref<ApplicationHistory[]>([]);
  const { loading, error } = createRequestState();
  const generating = ref(false);
  const uploading = ref(false);

  async function loadResumes() {
    try {
      resumes.value = await resumeApi.list();
    } catch {
      resumes.value = [];
    }
  }

  async function uploadResume(file: File): Promise<boolean> {
    uploading.value = true;
    error.value = null;
    try {
      await resumeApi.upload(file);
      await loadResumes();
      return true;
    } catch (e) {
      error.value = toErrorMessage(e, "Resume upload failed");
      return false;
    } finally {
      uploading.value = false;
    }
  }

  async function deleteResume(id: string) {
    try {
      await resumeApi.remove(id);
      resumes.value = resumes.value.filter((r) => r.id !== id);
    } catch (e) {
      error.value = toErrorMessage(e, "Failed to delete resume");
    }
  }

  async function loadApplications() {
    await runRequest(loading, error, "Failed to load applications", async () => {
      applications.value = await applicationApi.list();
    });
  }

  async function generate(vacancyId: string, resumeId: string): Promise<ApplicationView | null> {
    const application = await runRequest(
      generating,
      error,
      "Cover letter generation failed",
      async () => {
        const created = await applicationApi.generate(vacancyId, resumeId);
        await loadApplications();
        return created;
      },
    );
    return application ?? null;
  }

  async function markSent(id: string) {
    try {
      const updated = await applicationApi.markSent(id);
      applications.value = applications.value.map((a) => (a.id === id ? updated : a));
    } catch (e) {
      error.value = toErrorMessage(e, "Failed to mark application as sent");
    }
  }

  async function deleteApplication(id: string) {
    try {
      await applicationApi.remove(id);
      applications.value = applications.value.filter((a) => a.id !== id);
    } catch (e) {
      error.value = toErrorMessage(e, "Failed to delete application");
    }
  }

  async function loadHistory(applicationId: string) {
    try {
      history.value = await applicationApi.history(applicationId);
    } catch (e) {
      error.value = toErrorMessage(e, "Failed to load history");
    }
  }

  function clearHistory() {
    history.value = [];
  }

  return {
    resumes,
    applications,
    history,
    loading,
    error,
    generating,
    uploading,
    loadResumes,
    uploadResume,
    deleteResume,
    loadApplications,
    generate,
    markSent,
    deleteApplication,
    loadHistory,
    clearHistory,
  };
});
