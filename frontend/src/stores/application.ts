import { defineStore } from "pinia";
import { ref } from "vue";
import { applicationApi } from "@/api/application";
import { resumeApi } from "@/api/resume";
import type { ApplicationView, ApplicationHistory, Resume } from "@/types/application";

export const useApplicationStore = defineStore("application", () => {
  const resumes = ref<Resume[]>([]);
  const applications = ref<ApplicationView[]>([]);
  const history = ref<ApplicationHistory[]>([]);
  const loading = ref(false);
  const error = ref<string | null>(null);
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
      error.value = e instanceof Error ? e.message : "Resume upload failed";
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
      error.value = e instanceof Error ? e.message : "Failed to delete resume";
    }
  }

  async function loadApplications() {
    loading.value = true;
    error.value = null;
    try {
      applications.value = await applicationApi.list();
    } catch (e) {
      error.value = e instanceof Error ? e.message : "Failed to load applications";
    } finally {
      loading.value = false;
    }
  }

  async function generate(vacancyId: string, resumeId: string): Promise<ApplicationView | null> {
    generating.value = true;
    error.value = null;
    try {
      const application = await applicationApi.generate(vacancyId, resumeId);
      await loadApplications();
      return application;
    } catch (e) {
      error.value = e instanceof Error ? e.message : "Cover letter generation failed";
      return null;
    } finally {
      generating.value = false;
    }
  }

  async function markSent(id: string) {
    try {
      const updated = await applicationApi.markSent(id);
      applications.value = applications.value.map((a) => (a.id === id ? updated : a));
    } catch (e) {
      error.value = e instanceof Error ? e.message : "Failed to mark application as sent";
    }
  }

  async function deleteApplication(id: string) {
    try {
      await applicationApi.remove(id);
      applications.value = applications.value.filter((a) => a.id !== id);
    } catch (e) {
      error.value = e instanceof Error ? e.message : "Failed to delete application";
    }
  }

  async function loadHistory(applicationId: string) {
    try {
      history.value = await applicationApi.history(applicationId);
    } catch (e) {
      error.value = e instanceof Error ? e.message : "Failed to load history";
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
