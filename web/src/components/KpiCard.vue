<script setup lang="ts">
/**
 * One figure of the overview on a faint measuring grid, as in the concept: the title, the figure, one short line, and
 * the longer explanation behind an "i". `highlight` turns it bronze, for a figure that asks for attention (warranties
 * about to end); the icon says so too, colour is never the only sign. On a phone the cards sit two by two.
 */
import type { Component } from "vue";
import InfoTip from "@/components/InfoTip.vue";

defineProps<{
  label: string;
  value: string;
  unit?: string;
  /** The longer explanation, behind the "i". */
  note: string;
  icon: Component;
  highlight?: boolean;
  /** The one line under the figure; without it the note is that line and there is no "i". */
  short?: string;
  /** Colour the short line green, for good news such as a figure that grew. */
  good?: boolean;
}>();
</script>

<template>
  <article
    class="grid-texture relative min-w-0 rounded-panel border p-3.5 lg:px-5 lg:py-4"
    :class="highlight ? 'border-primary/70 bg-primary-wash' : 'border-border bg-surface'"
  >
    <div class="flex items-start justify-between gap-3">
      <div class="flex min-w-0 items-start gap-1.5">
        <h2
          class="text-sm font-semibold leading-snug lg:text-[0.9375rem]"
          :class="highlight ? 'text-primary' : 'text-text'"
        >
          {{ label }}
        </h2>
        <span v-if="short" class="max-lg:hidden"><InfoTip :about="label" :text="note" /></span>
      </div>
      <span
        class="grid size-8 shrink-0 place-items-center rounded-control border lg:size-9"
        :class="highlight ? 'border-primary/60 text-primary' : 'border-border text-muted'"
      >
        <component :is="icon" class="size-4 lg:size-[1.125rem]" aria-hidden="true" />
      </span>
    </div>
    <p class="mt-2 flex flex-wrap items-baseline gap-x-1 gap-y-1 lg:mt-1 lg:gap-x-1.5">
      <span
        class="figures text-[1.375rem] font-bold leading-none tracking-[-0.03em] lg:text-[2rem]"
        :class="{ 'text-primary': highlight }"
        >{{ value }}</span
      >
      <span v-if="unit" class="whitespace-nowrap text-sm text-muted lg:text-[0.9375rem]">{{
        unit
      }}</span>
    </p>
    <p
      class="mt-2 text-xs leading-snug lg:text-sm"
      :class="[
        highlight ? 'text-primary' : good ? 'text-success' : 'text-muted',
        { 'lg:truncate': short },
      ]"
      :title="short ? note : undefined"
    >
      {{ short ?? note }}
    </p>
  </article>
</template>
