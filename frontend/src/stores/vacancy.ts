import { defineStore } from "pinia";
import { ref } from "vue";
import { vacancyApi } from "@/api/vacancy";
import type {
  Vacancy,
  SearchFilters,
  SearchResponse,
  SkillFacet,
  VacancyUpdateEvent,
} from "@/types/vacancy";

export const useVacancyStore = defineStore("vacancy", () => {
  const results = ref<Vacancy[]>([]);
  const total = ref(0);
  const page = ref(0);
  const pageSize = ref(20);
  const loading = ref(false);
  const error = ref<string | null>(null);
  const currentVacancy = ref<Vacancy | null>(null);
  const events = ref<VacancyUpdateEvent[]>([]);
  const skillOptions = ref<SkillFacet[]>([]);
  let unsubscribe: (() => void) | null = null;

  async function search(filters: SearchFilters) {
    loading.value = true;
    error.value = null;
    try {
      const resp: SearchResponse = await vacancyApi.search(filters);
      results.value = resp.results;
      total.value = resp.total;
      page.value = resp.page;
      pageSize.value = resp.pageSize;
    } catch (e) {
      error.value = e instanceof Error ? e.message : "Search failed";
    } finally {
      loading.value = false;
    }
  }

  async function fetchById(id: string) {
    loading.value = true;
    error.value = null;
    currentVacancy.value = null;
    try {
      currentVacancy.value = await vacancyApi.getById(id);
    } catch (e) {
      error.value = e instanceof Error ? e.message : "Failed to load vacancy";
    } finally {
      loading.value = false;
    }
  }

  async function loadSkillOptions() {
    try {
      skillOptions.value = await vacancyApi.skills();
    } catch {
      skillOptions.value = [];
    }
  }

  function subscribe() {
    if (unsubscribe) return;
    unsubscribe = vacancyApi.subscribeUpdates((evt) => {
      events.value.unshift(evt);
      if (events.value.length > 100) events.value.length = 100;
    });
  }

  function unsubscribeUpdates() {
    if (unsubscribe) {
      unsubscribe();
      unsubscribe = null;
    }
  }

  return {
    results,
    total,
    page,
    pageSize,
    loading,
    error,
    currentVacancy,
    events,
    skillOptions,
    search,
    fetchById,
    loadSkillOptions,
    subscribe,
    unsubscribeUpdates,
  };
});
