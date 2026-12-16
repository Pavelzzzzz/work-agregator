<template>
  <div>
    <h1 class="text-2xl font-bold text-gray-900 mb-6">Applications</h1>

    <div v-if="store.error" class="text-red-600 text-sm p-4 bg-red-50 rounded-lg mb-6">
      {{ store.error }}
    </div>

    <section class="bg-white border rounded-lg p-6 mb-6">
      <h2 class="text-lg font-semibold text-gray-900 mb-4">Resumes</h2>
      <div class="flex items-center gap-3 flex-wrap">
        <input
          ref="fileInput"
          type="file"
          accept="application/pdf"
          class="text-sm"
          data-testid="resume-file"
          @change="onFileSelected"
        />
        <button
          class="bg-blue-600 text-white px-4 py-1.5 rounded-lg text-sm font-medium hover:bg-blue-700 disabled:opacity-40 disabled:cursor-not-allowed"
          :disabled="store.uploading"
          @click="triggerUpload"
        >
          {{ store.uploading ? "Uploading…" : "Upload PDF" }}
        </button>
      </div>
      <p v-if="!store.resumes.length" class="text-gray-400 text-sm mt-4">
        No resumes uploaded yet.
      </p>
      <ul v-else class="mt-4 space-y-2">
        <li
          v-for="r in store.resumes"
          :key="r.id"
          class="flex items-center justify-between border rounded-lg px-4 py-2 text-sm"
        >
          <div>
            <span class="font-medium text-gray-900">{{ r.fileName }}</span>
            <span class="text-gray-500 ml-2">uploaded {{ formatDate(r.createdAt) }}</span>
          </div>
          <button class="text-red-600 hover:underline" @click="store.deleteResume(r.id)">
            Delete
          </button>
        </li>
      </ul>
    </section>

    <section>
      <h2 class="text-lg font-semibold text-gray-900 mb-4">Applications</h2>
      <div v-if="store.loading"><Spinner /></div>
      <p v-else-if="!store.applications.length" class="text-gray-400 text-sm">
        No applications yet. Open a vacancy and generate a cover letter.
      </p>
      <div v-else class="space-y-4">
        <article v-for="a in store.applications" :key="a.id" class="bg-white border rounded-lg p-5">
          <div class="flex justify-between items-start gap-4 flex-wrap">
            <div class="min-w-0">
              <router-link
                v-if="a.vacancyId"
                :to="`/vacancies/${a.vacancyId}`"
                class="font-semibold text-blue-600 hover:underline"
              >
                {{ a.vacancyTitle || "View vacancy" }}
              </router-link>
              <span v-else class="font-semibold text-gray-900">
                {{ a.vacancyTitle || a.vacancyId }}
              </span>
              <p v-if="a.companyName" class="text-sm text-gray-500 mt-1">{{ a.companyName }}</p>
            </div>
            <div class="flex items-center gap-2">
              <StatusBadge :variant="statusVariant(a.status)">{{ a.status }}</StatusBadge>
              <button
                v-if="a.status === 'DRAFT'"
                class="border rounded-lg px-3 py-1 text-sm hover:bg-gray-50"
                @click="store.markSent(a.id)"
              >
                Mark as sent
              </button>
              <button
                class="text-red-600 hover:underline text-sm"
                @click="store.deleteApplication(a.id)"
              >
                Delete
              </button>
            </div>
          </div>

          <p v-if="a.sentAt" class="text-xs text-gray-400 mt-2">Sent {{ formatDate(a.sentAt) }}</p>

          <details v-if="a.coverLetter" class="mt-3">
            <summary class="text-sm text-blue-600 cursor-pointer hover:underline">
              Cover letter
            </summary>
            <pre class="mt-2 text-sm text-gray-700 whitespace-pre-wrap bg-gray-50 rounded-lg p-4">{{
              a.coverLetter
            }}</pre>
          </details>

          <div class="mt-3">
            <button
              v-if="historyFor !== a.id"
              class="text-sm text-gray-500 hover:underline"
              @click="openHistory(a.id)"
            >
              Show history
            </button>
            <div v-else>
              <button class="text-sm text-gray-500 hover:underline" @click="closeHistory">
                Hide history
              </button>
              <ul v-if="store.history.length" class="mt-2 space-y-2">
                <li v-for="h in store.history" :key="h.id" class="border rounded-lg p-3">
                  <div class="text-xs text-gray-400">
                    v{{ h.version }} &middot; {{ formatDate(h.createdAt) }}
                  </div>
                  <pre class="mt-1 text-sm text-gray-700 whitespace-pre-wrap">{{
                    h.coverLetter
                  }}</pre>
                </li>
              </ul>
              <p v-else class="text-sm text-gray-400 mt-2">No history entries.</p>
            </div>
          </div>
        </article>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { useApplicationStore } from "@/stores/application";
import Spinner from "@/components/common/Spinner.vue";
import StatusBadge from "@/components/common/StatusBadge.vue";

const store = useApplicationStore();
const fileInput = ref<HTMLInputElement | null>(null);
const historyFor = ref<string | null>(null);

onMounted(() => {
  store.loadResumes();
  store.loadApplications();
});

function triggerUpload() {
  fileInput.value?.click();
}

async function onFileSelected(event: Event) {
  const input = event.target as HTMLInputElement;
  const file = input.files?.[0];
  if (!file) return;
  const ok = await store.uploadResume(file);
  input.value = "";
  if (ok) historyFor.value = null;
}

async function openHistory(applicationId: string) {
  historyFor.value = applicationId;
  await store.loadHistory(applicationId);
}

function closeHistory() {
  historyFor.value = null;
  store.clearHistory();
}

function statusVariant(status: string): "green" | "yellow" | "gray" {
  return status === "SENT" ? "green" : "yellow";
}

function formatDate(d: string) {
  try {
    return new Date(d).toLocaleDateString();
  } catch {
    return d;
  }
}
</script>
