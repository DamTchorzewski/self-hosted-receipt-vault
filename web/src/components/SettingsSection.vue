<script setup lang="ts">
/** One part of the settings page: a heading on the left margin, the content on the sheet. */
defineProps<{ id: string; title: string; lead?: string }>();
</script>

<template>
  <section
    :aria-labelledby="id"
    class="grid gap-4 border-t border-rule py-8 first:border-t-0 first:pt-0 lg:grid-cols-[14rem_1fr] lg:gap-10"
  >
    <div>
      <h2 :id="id" class="text-lg font-semibold tracking-tight text-ink">{{ title }}</h2>
      <p v-if="lead" class="mt-1 text-sm leading-relaxed text-ink-soft">{{ lead }}</p>
    </div>
    <div class="min-w-0 max-w-2xl">
      <slot />
    </div>
  </section>
</template>
