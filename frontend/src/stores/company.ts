import { defineStore } from "pinia";
import { ref } from "vue";
import { companyApi } from "@/api/company";
import { createRequestState, runRequest } from "@/stores/request";
import type { Company } from "@/types/company";

export const useCompanyStore = defineStore("company", () => {
  const companies = ref<Company[]>([]);
  const total = ref(0);
  const page = ref(0);
  const pageSize = ref(20);
  const currentCompany = ref<Company | null>(null);
  const { loading, error } = createRequestState();

  async function fetchAll(pageToLoad = 0, sizeToLoad = 20) {
    await runRequest(loading, error, "Failed to load companies", async () => {
      const resp = await companyApi.list(pageToLoad, sizeToLoad);
      companies.value = resp.results;
      total.value = resp.total;
      page.value = resp.page;
      pageSize.value = resp.pageSize;
    });
  }

  async function fetchById(id: string) {
    currentCompany.value = null;
    await runRequest(loading, error, "Failed to load company", async () => {
      currentCompany.value = await companyApi.getById(id);
    });
  }

  async function fetchByName(name: string) {
    currentCompany.value = null;
    await runRequest(loading, error, "Failed to load company", async () => {
      currentCompany.value = await companyApi.getByName(name);
    });
  }

  return {
    companies,
    total,
    page,
    pageSize,
    currentCompany,
    loading,
    error,
    fetchAll,
    fetchById,
    fetchByName,
  };
});
