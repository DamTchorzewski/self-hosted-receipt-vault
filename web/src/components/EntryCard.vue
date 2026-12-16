<script setup lang="ts">
/**
 * The card of the pages before sign-in: a panel inside the scan frame, the bronze brackets the scanner draws around
 * a detected receipt.
 */
defineProps<{ title: string; intro?: string }>();
</script>

<template>
  <section class="scan-frame w-full max-w-[28rem] p-3.5" aria-labelledby="entry-title">
    <div class="rounded-panel border border-border bg-surface px-6 py-7 sm:px-8">
      <h1 id="entry-title" class="text-[1.625rem] font-bold leading-tight tracking-[-0.02em]">
        {{ title }}
      </h1>
      <p v-if="intro" class="mt-2 text-[0.9375rem] leading-relaxed text-muted">{{ intro }}</p>
      <div class="mt-7">
        <slot />
      </div>
    </div>
  </section>
</template>
