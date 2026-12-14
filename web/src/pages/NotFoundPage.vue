<script setup lang="ts">
import { RouterLink } from "vue-router";
import EmptyState from "@/components/EmptyState.vue";
</script>

<template>
  <h1 class="sr-only">Page not found</h1>
  <EmptyState
    title="No page at this address"
    body="The link may be old, or the page was moved. Your documents and items are where you left them."
  >
    <RouterLink
      to="/"
      class="font-semibold text-carbon underline underline-offset-4 hover:text-carbon-bright"
      >Go to the inbox</RouterLink
    >
  </EmptyState>
</template>
