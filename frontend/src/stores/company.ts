import { defineStore } from "pinia";
import { ref } from "vue";
import { companyApi } from "@/api/company";
import type { Company } from "@/types/company";

export const useCompanyStore = defineStore("company", () => {
  const companies = ref<Company[]>([]);
  const total = ref(0);
  const page = ref(0);
  const pageSize = ref(20);
  const currentCompany = ref<Company | null>(null);
  const loading = ref(false);
  const error = ref<string | null>(null);

  async function fetchAll(pageToLoad = 0, sizeToLoad = 20) {
    loading.value = true;
    error.value = null;
    try {
      const resp = await companyApi.list(pageToLoad, sizeToLoad);
      companies.value = resp.results;
      total.value = resp.total;
      page.value = resp.page;
      pageSize.value = resp.pageSize;
    } catch (e) {
      error.value = e instanceof Error ? e.message : "Failed to load companies";
    } finally {
      loading.value = false;
    }
  }

  async function fetchById(id: string) {
    loading.value = true;
    error.value = null;
    currentCompany.value = null;
    try {
      currentCompany.value = await companyApi.getById(id);
    } catch (e) {
      error.value = e instanceof Error ? e.message : "Failed to load company";
    } finally {
      loading.value = false;
    }
  }

  async function fetchByName(name: string) {
    loading.value = true;
    error.value = null;
    currentCompany.value = null;
    try {
      currentCompany.value = await companyApi.getByName(name);
    } catch (e) {
      error.value = e instanceof Error ? e.message : "Failed to load company";
    } finally {
      loading.value = false;
    }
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
