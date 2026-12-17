import { defineStore } from "pinia";
import { ref } from "vue";
import { vacancyApi } from "@/api/vacancy";
import { createRequestState, runRequest } from "@/stores/request";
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
  const { loading, error } = createRequestState();
  const currentVacancy = ref<Vacancy | null>(null);
  const events = ref<VacancyUpdateEvent[]>([]);
  const skillOptions = ref<SkillFacet[]>([]);
  let unsubscribe: (() => void) | null = null;

  async function search(filters: SearchFilters) {
    await runRequest(loading, error, "Search failed", async () => {
      const resp: SearchResponse = await vacancyApi.search(filters);
      results.value = resp.results;
      total.value = resp.total;
      page.value = resp.page;
      pageSize.value = resp.pageSize;
    });
  }

  async function fetchById(id: string) {
    currentVacancy.value = null;
    await runRequest(loading, error, "Failed to load vacancy", async () => {
      currentVacancy.value = await vacancyApi.getById(id);
    });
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
