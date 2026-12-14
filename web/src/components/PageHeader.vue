<script setup lang="ts">
defineProps<{ title: string; lead?: string }>();
</script>

<template>
  <header class="mb-10 flex flex-wrap items-end justify-between gap-4">
    <div>
      <h1 class="text-[1.75rem] font-bold leading-tight tracking-[-0.02em] text-ink sm:text-[2rem]">
        {{ title }}
      </h1>
      <p v-if="lead" class="mt-2 max-w-prose text-[0.9375rem] leading-relaxed text-ink-soft">
        {{ lead }}
      </p>
    </div>
    <slot name="actions" />
  </header>
</template>
