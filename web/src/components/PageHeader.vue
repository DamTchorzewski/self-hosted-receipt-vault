<script setup lang="ts">
/** `phoneQuiet`: on a phone the title is only for screen readers and the lead is left out, as in the phone concept. */
defineProps<{ title: string; lead?: string; phoneQuiet?: boolean }>();
</script>

<template>
  <header
    class="flex flex-wrap items-end justify-between gap-4"
    :class="phoneQuiet ? 'lg:mb-8' : 'mb-6 lg:mb-8'"
  >
    <div>
      <h1
        class="text-[1.75rem] font-bold leading-tight tracking-[-0.025em] sm:text-[2rem]"
        :class="{ 'sr-only lg:not-sr-only': phoneQuiet }"
      >
        {{ title }}
      </h1>
      <p
        v-if="lead"
        class="mt-1.5 max-w-prose text-[0.9375rem] leading-relaxed text-muted"
        :class="{ 'hidden lg:block': phoneQuiet }"
      >
        {{ lead }}
      </p>
    </div>
    <slot name="actions" />
  </header>
</template>
