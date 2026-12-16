import apiClient from "./client";
import type { Resume } from "@/types/application";

export const resumeApi = {
  list(): Promise<Resume[]> {
    return apiClient.get("/resumes").then((r) => r.data);
  },

  upload(file: File): Promise<Resume> {
    const form = new FormData();
    form.append("file", file);
    // "Content-Type": false removes the instance-wide application/json default
    // so the browser generates the multipart boundary itself.
    return apiClient
      .post("/resumes", form, { headers: { "Content-Type": false } })
      .then((r) => r.data);
  },

  remove(id: string): Promise<void> {
    return apiClient.delete(`/resumes/${id}`).then((r) => r.data);
  },
};
