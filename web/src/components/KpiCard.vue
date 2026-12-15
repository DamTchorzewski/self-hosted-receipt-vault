<script setup lang="ts">
/**
 * One figure of the overview on a faint measuring grid. `highlight` turns it bronze, for a figure that asks for
 * attention (warranties about to end); the icon says so too, colour is never the only sign.
 */
import type { Component } from "vue";

defineProps<{
  label: string;
  value: string;
  unit?: string;
  note: string;
  icon: Component;
  highlight?: boolean;
}>();
</script>

<template>
  <article
    class="grid-texture relative rounded-panel border p-5"
    :class="highlight ? 'border-primary/70 bg-primary-wash' : 'border-border bg-surface'"
  >
    <div class="flex items-start justify-between gap-3">
      <h2 class="text-[0.9375rem] font-semibold" :class="highlight ? 'text-primary' : 'text-text'">
        {{ label }}
      </h2>
      <span
        class="grid size-9 shrink-0 place-items-center rounded-control border"
        :class="highlight ? 'border-primary/60 text-primary' : 'border-border text-muted'"
      >
        <component :is="icon" class="size-[1.125rem]" aria-hidden="true" />
      </span>
    </div>
    <p class="mt-3 flex items-baseline gap-1.5">
      <span
        class="figures text-[2rem] font-bold leading-none tracking-[-0.03em]"
        :class="{ 'text-primary': highlight }"
        >{{ value }}</span
      >
      <span v-if="unit" class="whitespace-nowrap text-[0.9375rem] text-muted">{{ unit }}</span>
    </p>
    <p class="mt-2 text-sm text-muted">{{ note }}</p>
  </article>
</template>
