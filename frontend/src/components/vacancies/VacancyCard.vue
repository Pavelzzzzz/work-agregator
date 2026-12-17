<template>
  <router-link
    :to="`/vacancies/${vacancy.id}`"
    class="block border rounded-lg p-4 hover:shadow-md transition-shadow bg-white cursor-pointer"
  >
    <div class="flex justify-between items-start gap-4">
      <div class="flex-1 min-w-0">
        <h3 class="font-semibold text-gray-900 truncate">{{ vacancy.title || "Untitled" }}</h3>
        <p class="text-sm text-gray-500 mt-0.5">{{ vacancy.companyName }}</p>
      </div>
      <div v-if="salary" class="text-sm font-medium text-green-700 whitespace-nowrap">
        {{ salary }}
      </div>
    </div>
    <div class="flex flex-wrap gap-1.5 mt-3">
      <StatusBadge v-if="vacancy.employmentType" variant="blue">{{
        vacancy.employmentType
      }}</StatusBadge>
      <StatusBadge v-if="isRemote" variant="green">Remote</StatusBadge>
      <StatusBadge v-for="skill in vacancy.skills" :key="skill" variant="gray">{{
        skill
      }}</StatusBadge>
    </div>
    <div class="flex justify-between items-center mt-3 text-xs text-gray-400">
      <span>{{ vacancy.location }}</span>
      <span>{{ formatDate(vacancy.postedAt) }}</span>
    </div>
  </router-link>
</template>

<script setup lang="ts">
import { computed } from "vue";
import StatusBadge from "@/components/common/StatusBadge.vue";
import { formatDate, formatSalary } from "@/utils/format";
import type { Vacancy } from "@/types/vacancy";

const props = defineProps<{ vacancy: Vacancy }>();

const salary = computed(() =>
  formatSalary(props.vacancy.salaryMin, props.vacancy.salaryMax, props.vacancy.salaryCurrency),
);

const isRemote = computed(() => !props.vacancy.location);
</script>
