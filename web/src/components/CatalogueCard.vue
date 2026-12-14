<script setup lang="ts">
/**
 * The sign-in pages' card: a library catalogue card with its red header rule and ruled lines for the intro, a
 * perforation, and the form below on plain paper. The hole at the foot is where the card sat on the drawer rod.
 */
defineProps<{ title: string; number: string; intro?: string }>();
</script>

<template>
  <section class="w-full max-w-[27rem]" :aria-labelledby="`card-${number}`">
    <div class="index-card rounded-b-none px-6 pb-[1.75rem] sm:px-8">
      <div class="flex h-[4.5rem] items-end justify-between gap-4 pb-2">
        <h1 :id="`card-${number}`" class="text-[1.5rem] font-bold tracking-[-0.02em] text-ink">
          {{ title }}
        </h1>
        <span class="figures pb-1 font-mono text-xs uppercase tracking-widest text-stamp">
          No. {{ number }}
        </span>
      </div>
      <p v-if="intro" class="mt-[1.75rem] pt-[0.15rem] text-[0.9375rem] leading-7 text-ink-soft">
        {{ intro }}
      </p>
    </div>
    <div
      class="relative rounded-b-sheet border-t-2 border-dashed border-board-edge bg-paper px-6 pb-12 pt-6 shadow-[var(--shadow-sheet)] sm:px-8"
    >
      <slot />
      <span
        aria-hidden="true"
        class="absolute bottom-4 left-1/2 size-4 -translate-x-1/2 rounded-full bg-board shadow-[inset_0_1px_2px_rgb(0_0_0/0.18)]"
      />
    </div>
  </section>
</template>
