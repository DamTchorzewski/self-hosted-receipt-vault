<script setup lang="ts">
/** One part of the settings page: a panel with its heading and what it is for. */
defineProps<{ id: string; title: string; lead?: string }>();
</script>

<template>
  <section :aria-labelledby="id" class="rounded-panel border border-border bg-surface p-5 sm:p-7">
    <div class="mb-6">
      <h2 :id="id" class="text-lg font-bold tracking-[-0.01em]">{{ title }}</h2>
      <p v-if="lead" class="mt-1 text-sm leading-relaxed text-muted">{{ lead }}</p>
    </div>
    <div class="min-w-0 max-w-2xl">
      <slot />
    </div>
  </section>
</template>
