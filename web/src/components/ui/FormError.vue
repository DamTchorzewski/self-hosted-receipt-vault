<script setup lang="ts">
/** What went wrong with a form, in the rubber-stamp colour; announced to screen readers. */
defineProps<{ message?: string | null }>();
</script>

<template>
  <p
    v-if="message"
    role="alert"
    class="rounded-control border-l-4 border-stamp bg-stamp-wash px-3 py-2 text-sm text-ink"
  >
    {{ message }}
  </p>
</template>
