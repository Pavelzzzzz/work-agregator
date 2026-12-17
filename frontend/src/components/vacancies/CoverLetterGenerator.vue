<template>
  <div>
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
          {{ buttonLabel }}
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
</template>

<script setup lang="ts">
import { computed, ref, watch } from "vue";
import { useApplicationStore } from "@/stores/application";

const props = defineProps<{ vacancyId: string }>();

const appStore = useApplicationStore();
const selectedResumeId = ref("");
const generatedLetter = ref<string | null>(null);

const existingApplication = computed(
  () => appStore.applications.find((a) => a.vacancyId === props.vacancyId) ?? null,
);

const buttonLabel = computed(() => {
  if (appStore.generating) return "Generating…";
  return existingApplication.value ? "Regenerate" : "Generate";
});

watch(
  () => props.vacancyId,
  () => {
    generatedLetter.value = null;
  },
);

async function generateLetter() {
  if (!selectedResumeId.value) return;
  generatedLetter.value = null;
  const application = await appStore.generate(props.vacancyId, selectedResumeId.value);
  if (application) generatedLetter.value = application.coverLetter;
}

// Expose nothing to parent: the generator fully owns its state.
</script>
