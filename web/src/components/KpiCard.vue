<script setup lang="ts">
/**
 * One figure of the overview on a faint measuring grid. `highlight` turns it bronze, for a figure that asks for
 * attention (warranties about to end); the icon says so too, colour is never the only sign. On a phone the cards sit
 * two by two, as small tiles with the `short` note when there is one.
 */
import type { Component } from "vue";

defineProps<{
  label: string;
  value: string;
  unit?: string;
  note: string;
  icon: Component;
  highlight?: boolean;
  /** The note for a phone tile, when the full one is too long for it. */
  short?: string;
}>();
</script>

<template>
  <article
    class="grid-texture relative min-w-0 rounded-panel border p-3.5 lg:p-5"
    :class="highlight ? 'border-primary/70 bg-primary-wash' : 'border-border bg-surface'"
  >
    <div class="flex items-start justify-between gap-3">
      <h2
        class="text-sm font-semibold leading-snug lg:text-[0.9375rem]"
        :class="highlight ? 'text-primary' : 'text-text'"
      >
        {{ label }}
      </h2>
      <span
        class="grid size-8 shrink-0 place-items-center rounded-control border lg:size-9"
        :class="highlight ? 'border-primary/60 text-primary' : 'border-border text-muted'"
      >
        <component :is="icon" class="size-4 lg:size-[1.125rem]" aria-hidden="true" />
      </span>
    </div>
    <p class="mt-2.5 flex flex-wrap items-baseline gap-x-1.5 gap-y-1 lg:mt-3">
      <span
        class="figures text-[1.5rem] font-bold leading-none tracking-[-0.03em] lg:text-[2rem]"
        :class="{ 'text-primary': highlight }"
        >{{ value }}</span
      >
      <span v-if="unit" class="whitespace-nowrap text-sm text-muted lg:text-[0.9375rem]">{{
        unit
      }}</span>
    </p>
    <p class="mt-2 text-xs leading-snug text-muted lg:hidden">{{ short ?? note }}</p>
    <p class="mt-2 hidden text-sm text-muted lg:block">{{ note }}</p>
  </article>
</template>
