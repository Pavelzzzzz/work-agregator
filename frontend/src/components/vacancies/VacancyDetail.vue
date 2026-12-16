<template>
  <div>
    <router-link to="/vacancies" class="text-sm text-blue-600 hover:underline mb-4 inline-block">
      &larr; Back to vacancies
    </router-link>
    <div v-if="store.loading"><Spinner /></div>
    <div v-else-if="store.error" class="text-red-600 text-sm p-4 bg-red-50 rounded-lg">
      {{ store.error }}
    </div>
    <div v-else-if="v" class="bg-white border rounded-lg p-6">
      <div class="flex justify-between items-start gap-4">
        <div class="flex-1 min-w-0">
          <h1 class="text-2xl font-bold text-gray-900">{{ v.title }}</h1>
          <router-link :to="companyRoute" class="text-lg text-blue-600 hover:underline mt-1 block">
            {{ v.companyName }}
          </router-link>
        </div>
        <div v-if="salary" class="text-lg font-semibold text-green-700 whitespace-nowrap">
          {{ salary }}
        </div>
      </div>

      <div class="flex flex-wrap gap-2 mt-4">
        <StatusBadge v-if="v.employmentType" variant="blue">{{ v.employmentType }}</StatusBadge>
        <StatusBadge v-if="!v.location" variant="green">Remote</StatusBadge>
        <StatusBadge v-for="s in v.skills" :key="s" variant="gray">{{ s }}</StatusBadge>
      </div>

      <div class="mt-4 text-sm text-gray-500 space-y-1">
        <p v-if="v.location"><strong>Location:</strong> {{ v.location }}</p>
        <p v-if="v.experienceRequired"><strong>Experience:</strong> {{ v.experienceRequired }}</p>
        <p><strong>Posted:</strong> {{ formatDate(v.postedAt) }}</p>
        <p><strong>Source:</strong> {{ v.sourceName }}</p>
      </div>

      <div v-if="v.description" class="mt-6">
        <h2 class="text-lg font-semibold text-gray-900 mb-2">Description</h2>
        <div class="prose prose-sm max-w-none text-gray-700" v-html="v.description" />
      </div>

      <div v-if="v.requirements" class="mt-6">
        <h2 class="text-lg font-semibold text-gray-900 mb-2">Requirements</h2>
        <div
          class="prose prose-sm max-w-none text-gray-700 whitespace-pre-wrap"
          v-html="v.requirements"
        />
      </div>

      <div v-if="v.responsibilities" class="mt-6">
        <h2 class="text-lg font-semibold text-gray-900 mb-2">Responsibilities</h2>
        <div
          class="prose prose-sm max-w-none text-gray-700 whitespace-pre-wrap"
          v-html="v.responsibilities"
        />
      </div>

      <a
        v-if="v.url"
        :href="v.url"
        target="_blank"
        rel="noopener noreferrer"
        class="inline-block mt-6 bg-blue-600 text-white px-6 py-2 rounded-lg text-sm font-medium hover:bg-blue-700"
      >
        Open on {{ v.sourceName }} &rarr;
      </a>

      <div class="mt-8 border-t pt-6">
        <h2 class="text-lg font-semibold text-gray-900 mb-3">AI cover letter</h2>
        <p v-if="!appStore.resumes.length" class="text-sm text-gray-500">
          Upload a resume on the
          <router-link to="/applications" class="text-blue-600 hover:underline">
            Applications
          </router-link>
          page to enable cover-letter generation.
        </p>
        <template v-else>
          <div class="flex items-center gap-3 flex-wrap">
            <select v-model="selectedResumeId" class="border rounded-lg px-3 py-1.5 text-sm">
              <option v-for="r in appStore.resumes" :key="r.id" :value="r.id">
                {{ r.fileName }}
              </option>
            </select>
            <button
              class="bg-blue-600 text-white px-4 py-1.5 rounded-lg text-sm font-medium hover:bg-blue-700 disabled:opacity-40 disabled:cursor-not-allowed"
              :disabled="appStore.generating"
              @click="generateLetter"
            >
              {{
                appStore.generating
                  ? "Generating…"
                  : existingApplication
                    ? "Regenerate"
                    : "Generate"
              }}
            </button>
            <router-link
              v-if="existingApplication"
              to="/applications"
              class="text-sm text-blue-600 hover:underline"
            >
              View in Applications &rarr;
            </router-link>
          </div>
          <p v-if="appStore.error" class="text-red-600 text-sm mt-3">{{ appStore.error }}</p>
          <pre
            v-if="generatedLetter"
            class="mt-4 text-sm text-gray-700 whitespace-pre-wrap bg-gray-50 rounded-lg p-4"
            >{{ generatedLetter }}</pre>
        </template>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { useRoute } from "vue-router";
import { useVacancyStore } from "@/stores/vacancy";
import { useApplicationStore } from "@/stores/application";
import Spinner from "@/components/common/Spinner.vue";
import StatusBadge from "@/components/common/StatusBadge.vue";

const route = useRoute();
const store = useVacancyStore();
const appStore = useApplicationStore();

const selectedResumeId = ref("");
const generatedLetter = ref<string | null>(null);

const existingApplication = computed(
  () => appStore.applications.find((a) => a.vacancyId === route.params.id) ?? null,
);

const v = computed(() => store.currentVacancy);

const companyRoute = computed(() => {
  const name = v.value?.companyName;
  if (!name) return "";
  return `/companies/${encodeURIComponent(name)}`;
});

const salary = computed(() => {
  if (!v.value) return null;
  const { salaryMin, salaryMax, salaryCurrency } = v.value;
  if (salaryMin === null && salaryMax === null) return null;
  const fmt = (val: number) => val.toLocaleString();
  const cur = salaryCurrency || "";
  if (salaryMin !== null && salaryMax !== null) {
    if (salaryMin === salaryMax) return `${fmt(salaryMin)} ${cur}`;
    return `${fmt(salaryMin)}–${fmt(salaryMax)} ${cur}`;
  }
  if (salaryMin !== null) return `from ${fmt(salaryMin)} ${cur}`;
  return `up to ${fmt(salaryMax!)} ${cur}`;
});

function formatDate(d: string) {
  try {
    return new Date(d).toLocaleDateString();
  } catch {
    return d;
  }
}

function loadVacancy(id: string) {
  generatedLetter.value = null;
  if (id) store.fetchById(id);
}

async function generateLetter() {
  if (!selectedResumeId.value) return;
  generatedLetter.value = null;
  const application = await appStore.generate(route.params.id as string, selectedResumeId.value);
  if (application) generatedLetter.value = application.coverLetter;
}

onMounted(() => {
  loadVacancy(route.params.id as string);
  appStore.loadResumes().then(() => {
    if (appStore.resumes.length && !selectedResumeId.value) {
      selectedResumeId.value = appStore.resumes[0].id;
    }
  });
  appStore.loadApplications();
});

watch(
  () => route.params.id,
  (newId) => {
    if (newId && typeof newId === "string") loadVacancy(newId);
  },
);
</script>
