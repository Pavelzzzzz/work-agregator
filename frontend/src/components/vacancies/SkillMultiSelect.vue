<template>
  <div class="relative">
    <div
      v-if="open"
      class="fixed inset-0 z-10"
      data-testid="skill-multiselect-backdrop"
      @click="open = false"
    ></div>
    <button
      type="button"
      class="relative z-20 w-48 border rounded-lg px-3 py-2 text-sm bg-white text-left flex items-center justify-between gap-2 focus:outline-none focus:ring-2 focus:ring-blue-500"
      data-testid="skill-multiselect-toggle"
      @click="open = !open"
    >
      <span class="truncate">{{ label }}</span>
      <span class="text-gray-400 text-xs">▼</span>
    </button>
    <div
      v-if="open"
      class="absolute z-30 mt-1 w-64 bg-white border rounded-lg shadow-lg"
      data-testid="skill-multiselect-panel"
    >
      <div class="p-2 border-b border-gray-100">
        <input
          v-model="filter"
          type="text"
          placeholder="Filter skills..."
          class="w-full border rounded px-2 py-1 text-sm focus:outline-none focus:ring-1 focus:ring-blue-500"
          data-testid="skill-filter"
        />
      </div>
      <ul class="max-h-60 overflow-y-auto py-1">
        <li v-for="s in visibleOptions" :key="s.name">
          <label
            class="flex items-center gap-2 px-3 py-1.5 text-sm cursor-pointer hover:bg-gray-50"
          >
            <input
              type="checkbox"
              class="rounded"
              :checked="selected.includes(s.name)"
              @change="toggle(s.name)"
            />
            <span class="flex-1 truncate">{{ s.name }}</span>
            <span class="text-gray-400 text-xs">{{ s.count }}</span>
          </label>
        </li>
        <li v-if="!visibleOptions.length" class="px-3 py-2 text-sm text-gray-400">
          No skills found
        </li>
      </ul>
      <div v-if="selected.length" class="p-2 border-t border-gray-100 flex justify-between">
        <span class="text-xs text-gray-500">{{ selected.length }} selected</span>
        <button type="button" class="text-xs text-blue-600 hover:underline" @click="clear">
          Clear
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from "vue";
import type { SkillFacet } from "@/types/vacancy";

const props = defineProps<{
  options: SkillFacet[];
  modelValue: string[];
}>();

const emit = defineEmits<{ "update:modelValue": [string[]] }>();

const open = ref(false);
const filter = ref("");

const selected = computed(() => props.modelValue);

const visibleOptions = computed(() => {
  const q = filter.value.trim().toLowerCase();
  if (!q) return props.options;
  return props.options.filter((s) => s.name.toLowerCase().includes(q));
});

const label = computed(() => {
  const n = selected.value.length;
  if (n === 0) return "All skills";
  return n === 1 ? selected.value[0] : `${n} skills`;
});

function toggle(name: string) {
  const next = selected.value.includes(name)
    ? selected.value.filter((s) => s !== name)
    : [...selected.value, name];
  emit("update:modelValue", next);
}

function clear() {
  emit("update:modelValue", []);
}
</script>
