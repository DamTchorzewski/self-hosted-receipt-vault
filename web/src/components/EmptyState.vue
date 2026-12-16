<script setup lang="ts">
/** An empty page inside the scan frame: what will be here and how to put it there. */
import type { Component } from "vue";

defineProps<{ title: string; body: string; icon?: Component }>();
</script>

<template>
  <section class="scan-frame max-w-2xl" aria-labelledby="empty-title">
    <div
      class="grid-texture rounded-panel border border-border bg-surface px-6 py-8 sm:px-9 sm:py-10"
    >
      <component
        :is="icon"
        v-if="icon"
        class="mb-5 size-7 text-primary"
        aria-hidden="true"
        :stroke-width="1.75"
      />
      <h2 id="empty-title" class="text-xl font-bold tracking-[-0.01em]">{{ title }}</h2>
      <p class="mt-2 max-w-prose text-[0.9375rem] leading-relaxed text-muted">{{ body }}</p>
      <div v-if="$slots.default" class="mt-6">
        <slot />
      </div>
    </div>
  </section>
</template>
