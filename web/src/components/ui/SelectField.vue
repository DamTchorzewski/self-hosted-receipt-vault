<script setup lang="ts" generic="T extends string">
import { useId } from "vue";

const model = defineModel<T>({ required: true });
const props = defineProps<{
  label: string;
  options: { value: T; label: string }[];
  hideLabel?: boolean;
}>();
const id = useId();
</script>

<template>
  <div class="grid gap-1.5">
    <label :for="id" :class="props.hideLabel ? 'sr-only' : 'text-sm font-semibold text-ink'">{{
      props.label
    }}</label>
    <select
      :id="id"
      v-model="model"
      class="min-h-10 rounded-control border border-board-edge bg-paper px-2.5 text-[0.9375rem] text-ink focus-visible:border-carbon-bright"
    >
      <option v-for="option in props.options" :key="option.value" :value="option.value">
        {{ option.label }}
      </option>
    </select>
  </div>
</template>
