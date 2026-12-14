<script setup lang="ts">
/** An empty page, written on an index card: what will be here and how to put it there. */
defineProps<{ title: string; body: string }>();
</script>

<template>
  <section class="index-card max-w-xl px-6 pb-[1.75rem] sm:px-8" aria-labelledby="empty-title">
    <h2
      id="empty-title"
      class="flex h-[4.5rem] items-end pb-2 text-xl font-semibold tracking-tight text-ink"
    >
      {{ title }}
    </h2>
    <p class="mt-[1.75rem] max-w-prose pt-[0.15rem] text-[0.9375rem] leading-7 text-ink-soft">
      {{ body }}
    </p>
    <div v-if="$slots.default" class="mt-[1.75rem] leading-7">
      <slot />
    </div>
  </section>
</template>
