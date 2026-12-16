import apiClient from "./client";
import type { ApplicationView, ApplicationHistory } from "@/types/application";

export const applicationApi = {
  generate(vacancyId: string, resumeId: string): Promise<ApplicationView> {
    return apiClient.post("/applications/generate", { vacancyId, resumeId }).then((r) => r.data);
  },

  list(): Promise<ApplicationView[]> {
    return apiClient.get("/applications").then((r) => r.data);
  },

  getById(id: string): Promise<ApplicationView> {
    return apiClient.get(`/applications/${id}`).then((r) => r.data);
  },

  markSent(id: string): Promise<ApplicationView> {
    return apiClient.post(`/applications/${id}/sent`).then((r) => r.data);
  },

  history(id: string): Promise<ApplicationHistory[]> {
    return apiClient.get(`/applications/${id}/history`).then((r) => r.data);
  },

  remove(id: string): Promise<void> {
    return apiClient.delete(`/applications/${id}`).then((r) => r.data);
  },
};
